package com.example.standupbot.intelligence;
import java.time.Instant;
import java.util.List;
public final class IntelligenceDtos {
    private IntelligenceDtos() {}
    public record AnalysisResponse(Long id, Long blockerId, String category, String severity,
            List<String> requiredSkills, String explanation, List<String> possibleCauses,
            List<String> debuggingSteps, List<String> possibleSolutions, Instant analyzedAt, String provider) {}
    public record DeveloperRecommendation(Long memberId, String name, double skillMatchScore,
            Integer openBlockerCount, String explanation) {}
    public record SimilarBlocker(Long blockerId, String description, String status,
            Long assignedMemberId, double similarityScore) {}
    public record EscalationRecommendation(Long blockerId, String severity, String reason,
            boolean deadlinePassed, int consecutiveReports, boolean helpRequested) {}
}
