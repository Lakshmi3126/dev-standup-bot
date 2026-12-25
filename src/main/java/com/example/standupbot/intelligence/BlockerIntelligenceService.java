
package com.example.standupbot.intelligence;

import com.example.standupbot.entity.*;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.exception.ValidationException;
import com.example.standupbot.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static com.example.standupbot.intelligence.IntelligenceDtos.*;

@Service
public class BlockerIntelligenceService {

    private static final Set<String> CATEGORIES = Set.of(
            "Backend", "Frontend", "Database", "API",
            "DevOps", "Cloud", "Security", "Other"
    );

    private static final Set<String> SEVERITIES =
            Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final BlockerRepository blockers;
    private final StandupRepository standups;
    private final BlockerAiAnalysisRepository analyses;
    private final BlockerCommentRepository comments;
    private final BlockerAnalysisProvider provider;
    private final MemberSkillsDirectory skills;
    private final Clock clock;

    public BlockerIntelligenceService(
            BlockerRepository blockers,
            StandupRepository standups,
            BlockerAiAnalysisRepository analyses,
            BlockerCommentRepository comments,
            BlockerAnalysisProvider provider,
            MemberSkillsDirectory skills,
            Clock clock) {

        this.blockers = blockers;
        this.standups = standups;
        this.analyses = analyses;
        this.comments = comments;
        this.provider = provider;
        this.skills = skills;
        this.clock = clock;
    }

    @Transactional
    public AnalysisResponse analyze(Long blockerId) {

        Blocker blocker = get(blockerId);
        BlockerAiAnalysis previous = latest(blockerId);

        if (previous != null
                && Objects.equals(
                previous.getSourceDescription(),
                blocker.getDescription())
                && !isFallbackAnalysis(previous.getProviderName())) {

            return response(previous);
        }

        BlockerAnalysisProvider.Analysis result =
                provider.analyze(blocker.getDescription());

        validate(result);

        BlockerAiAnalysis row = new BlockerAiAnalysis();

        row.setBlockerId(blockerId);
        row.setCategory(result.category());
        row.setSeverity(result.severity());

        row.setRequiredSkills(
                String.join("\n", clean(result.requiredSkills()))
        );

        row.setExplanation(result.explanation());

        row.setPossibleCauses(
                String.join("\n", clean(result.causes()))
        );

        row.setDebuggingSteps(
                String.join("\n", clean(result.debuggingSteps()))
        );

        row.setPossibleSolutions(
                String.join("\n", clean(result.solutions()))
        );

        row.setAnalyzedAt(clock.instant());

        String resultProvider = result.providerName();

        row.setProviderName(
                resultProvider == null || resultProvider.isBlank()
                        ? provider.name()
                        : resultProvider
        );

        row.setSourceDescription(blocker.getDescription());

        return response(analyses.save(row));
    }

    private boolean isFallbackAnalysis(String providerName) {

        if (providerName == null || providerName.isBlank()) {
            return true;
        }

        String normalized =
                providerName.toLowerCase(Locale.ROOT);

        return normalized.contains("fallback")
                || normalized.contains("keyword-rule")
                || normalized.contains("keyword rule")
                || normalized.contains("heuristic");
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> history(Long blockerId) {

        get(blockerId);

        return analyses.findByBlockerIdOrderByAnalyzedAtDesc(blockerId)
                .stream()
                .map(this::response)
                .toList();
    }

    // --------------------------------------------------
    // DEVELOPER RECOMMENDATIONS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<DeveloperRecommendation> recommendations(
            Long teamId,
            Long blockerId) {

        Blocker blocker = get(blockerId);

        if (!teamId(blocker).equals(teamId)) {
            throw new ResourceNotFoundException("Blocker not found");
        }

        BlockerAiAnalysis analysis = latest(blockerId);

        if (analysis == null) {
            return List.of();
        }

        Set<String> required =
                skillSet(lines(analysis.getRequiredSkills()));

        // If Gemini returned no skills, use its category.
        if (required.isEmpty()) {
            required = skillSet(
                    List.of(analysis.getCategory())
            );
        }

        if (required.isEmpty()) {
            return List.of();
        }

        List<MemberSkillsDirectory.MemberSkills> team =
                skills.listTeamMembers(teamId);

        if (team == null || team.isEmpty()) {
            return List.of();
        }

        Set<String> requiredSkills = required;

        return team.stream()
                .filter(Objects::nonNull)
                .map(member -> {

                    Set<String> actual = skillSet(
                            member.skills() == null
                                    ? List.of()
                                    : member.skills()
                    );

                    long matches = requiredSkills.stream()
                            .filter(requiredSkill ->
                                    actual.stream().anyMatch(actualSkill ->
                                            skillsMatch(
                                                    requiredSkill,
                                                    actualSkill
                                            )
                                    )
                            )
                            .count();

                    double match =
                            100d * matches / requiredSkills.size();

                    Integer workload = member.openBlockerCount();

                    // Reduce score based on current open assignments.
                    if (workload != null) {
                        match *= 1d / (
                                1d + Math.max(
                                        0,
                                        Math.min(workload, 10)
                                ) * 0.08d
                        );
                    }

                    return new DeveloperRecommendation(
                            member.memberId(),
                            member.name(),
                            Math.round(match * 10d) / 10d,
                            workload,
                            matches + " of "
                                    + requiredSkills.size()
                                    + " required skills matched"
                                    + (workload == null
                                    ? "; workload unavailable"
                                    : "; score adjusted for "
                                    + workload
                                    + " open assignments")
                    );
                })
                .filter(r ->
                        r.memberId() != null
                                && r.skillMatchScore() > 0
                )
                .sorted(
                        Comparator.comparingDouble(
                                        DeveloperRecommendation::skillMatchScore
                                )
                                .reversed()
                                .thenComparing(
                                        DeveloperRecommendation::name,
                                        Comparator.nullsLast(
                                                String.CASE_INSENSITIVE_ORDER
                                        )
                                )
                )
                .limit(5)
                .toList();
    }

    // --------------------------------------------------
    // SKILL MATCHING
    // --------------------------------------------------

    private Set<String> skillSet(List<String> input) {

        if (input == null) {
            return Set.of();
        }

        return input.stream()
                .filter(Objects::nonNull)
                .map(s -> s.toLowerCase(Locale.ROOT)
                        .replace("postgresql", "postgres")
                        .replace("javascript", "js")
                        .replace("typescript", "ts")
                        .replaceAll("[^a-z0-9+#]", " ")
                        .trim()
                        .replaceAll("\\s+", " "))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toSet());
    }

    private boolean skillsMatch(
            String required,
            String actual) {

        if (required.equals(actual)) {
            return true;
        }

        if (isDatabaseSkill(required)
                && isDatabaseSkill(actual)) {
            return true;
        }

        if (isBackendSkill(required)
                && isBackendSkill(actual)) {
            return true;
        }

        return false;
    }

    private boolean isDatabaseSkill(String skill) {

        return skill.matches(
                ".*\\b(database|db|sql|mysql|postgres|"
                        + "jdbc|oracle|mongodb|mongo|mariadb|"
                        + "database administration)\\b.*"
        );
    }

    private boolean isBackendSkill(String skill) {

        return skill.matches(
                ".*\\b(backend|spring|spring boot|"
                        + "java|node|nodejs|express|django|flask)\\b.*"
        );
    }

    // --------------------------------------------------
    // SIMILAR BLOCKERS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<SimilarBlocker> similar(Long blockerId) {

        Blocker source = get(blockerId);
        Set<String> sourceTokens =
                tokens(source.getDescription());

        return blockers.findByTeamIdOrderByLastReportedAtDesc(
                        teamId(source))
                .stream()
                .filter(candidate ->
                        !candidate.getId().equals(blockerId))
                .map(candidate -> {

                    Set<String> other =
                            tokens(candidate.getDescription());

                    Set<String> overlap =
                            new HashSet<>(sourceTokens);

                    overlap.retainAll(other);

                    Set<String> union =
                            new HashSet<>(sourceTokens);

                    union.addAll(other);

                    double score = union.isEmpty()
                            ? 0
                            : (double) overlap.size() / union.size();

                    return new SimilarBlocker(
                            candidate.getId(),
                            candidate.getDescription(),
                            candidate.getLifecycleStatus().name(),
                            candidate.getAssignedMemberId(),
                            Math.round(score * 1000d) / 1000d
                    );
                })
                .filter(item -> item.similarityScore() >= 0.2)
                .sorted(
                        Comparator.comparingDouble(
                                SimilarBlocker::similarityScore
                        ).reversed()
                )
                .limit(10)
                .toList();
    }

    // --------------------------------------------------
    // TROUBLESHOOTING
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public AnalysisResponse troubleshooting(Long blockerId) {

        get(blockerId);

        BlockerAiAnalysis latest = latest(blockerId);

        if (latest == null) {
            throw new ResourceNotFoundException(
                    "Analyze blocker before requesting troubleshooting"
            );
        }

        return response(latest);
    }

    // --------------------------------------------------
    // ESCALATION RECOMMENDATIONS
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<EscalationRecommendation> escalations(Long teamId) {

        Instant now = clock.instant();

        return blockers.findByTeamIdOrderByLastReportedAtDesc(teamId)
                .stream()
                .filter(b -> !closed(b))
                .map(b -> {

                    String severity = Optional.ofNullable(
                                    latest(b.getId()))
                            .map(BlockerAiAnalysis::getSeverity)
                            .orElse("UNKNOWN");

                    boolean overdue =
                            b.getResolutionDeadline() != null
                                    && b.getResolutionDeadline()
                                    .isBefore(now);

                    boolean old =
                            b.getFirstReportedAt() != null
                                    && b.getFirstReportedAt()
                                    .isBefore(now.minus(Duration.ofDays(3)));

                    boolean help =
                            b.getAssignedMemberId() != null
                                    && comments.findByBlockerIdOrderByCreatedAtAsc(
                                            b.getId())
                                    .stream()
                                    .filter(c ->
                                            c.getAuthorMemberId().equals(
                                                    b.getAssignedMemberId()))
                                    .map(c ->
                                            c.getText().toLowerCase(
                                                    Locale.ROOT))
                                    .anyMatch(t ->
                                            t.contains("need help")
                                                    || t.contains("please help")
                                                    || t.contains("need support")
                                                    || t.contains("escalate")
                                    );

                    String reason = overdue
                            ? "Resolution deadline has passed"
                            : help
                            ? "Assigned developer requested help"
                            : old
                            ? "Blocker has remained unresolved for more than three days"
                            : b.getConsecutiveDays() >= 3
                            ? "Blocker was repeatedly reported"
                            : "High severity requires review";

                    return new EscalationRecommendation(
                            b.getId(),
                            severity,
                            reason,
                            overdue,
                            b.getConsecutiveDays(),
                            help
                    );
                })
                .filter(e ->
                        e.deadlinePassed()
                                || e.helpRequested()
                                || e.consecutiveReports() >= 3
                                || e.severity().equals("HIGH")
                                || e.severity().equals("CRITICAL")
                                || e.reason().contains("three days")
                )
                .toList();
    }

    // --------------------------------------------------
    // VALIDATION AND HELPERS
    // --------------------------------------------------

    private void validate(
            BlockerAnalysisProvider.Analysis result) {

        if (result == null
                || !CATEGORIES.contains(result.category())
                || !SEVERITIES.contains(result.severity())
                || result.explanation() == null
                || result.explanation().isBlank()
                || provider.name() == null
                || provider.name().isBlank()) {

            throw new ValidationException(
                    "Analysis provider returned an invalid result"
            );
        }
    }

    private List<String> clean(List<String> values) {

        if (values == null) {
            return List.of();
        }

        return values.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .toList();
    }

    private Set<String> tokens(String text) {

        if (text == null) {
            return Set.of();
        }

        return Arrays.stream(
                        text.toLowerCase(Locale.ROOT)
                                .replaceAll("[^a-z0-9+#]", " ")
                                .split("\\s+")
                )
                .filter(t -> t.length() > 2
                        && !Set.of(
                        "the", "and", "for", "with",
                        "from", "that", "this",
                        "when", "then"
                ).contains(t))
                .collect(Collectors.toSet());
    }

    private List<String> lines(String value) {

        if (value == null || value.isBlank()) {
            return List.of();
        }

        return Arrays.stream(value.split("\\R"))
                .filter(s -> !s.isBlank())
                .toList();
    }

    private AnalysisResponse response(BlockerAiAnalysis row) {

        return new AnalysisResponse(
                row.getId(),
                row.getBlockerId(),
                row.getCategory(),
                row.getSeverity(),
                lines(row.getRequiredSkills()),
                row.getExplanation(),
                lines(row.getPossibleCauses()),
                lines(row.getDebuggingSteps()),
                lines(row.getPossibleSolutions()),
                row.getAnalyzedAt(),
                row.getProviderName()
        );
    }

    private Blocker get(Long id) {

        return blockers.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Blocker not found"));
    }

    private BlockerAiAnalysis latest(Long id) {

        return analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(id)
                .orElse(null);
    }

    private Long teamId(Blocker blocker) {

        return standups.findById(blocker.getStandupId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Blocker not found"))
                .getTeamId();
    }

    private boolean closed(Blocker blocker) {

        return blocker.getLifecycleStatus()
                == Blocker.LifecycleStatus.RESOLVED
                || blocker.getLifecycleStatus()
                == Blocker.LifecycleStatus.CLOSED;
    }
}
