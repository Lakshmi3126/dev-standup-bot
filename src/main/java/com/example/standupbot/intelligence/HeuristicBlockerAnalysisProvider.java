package com.example.standupbot.intelligence;

import java.util.*;

/** Explicit offline fallback: keyword rules, not an LLM. */
public class HeuristicBlockerAnalysisProvider implements BlockerAnalysisProvider {
    private static final Map<String, List<String>> CATEGORY_TERMS = Map.of(
            "Backend", List.of("spring", "java", "backend", "service", "server", "exception"),
            "Frontend", List.of("react", "javascript", "typescript", "css", "browser", "frontend", "ui"),
            "Database", List.of("database", "postgres", "sql", "mysql", "query", "jdbc", "migration"),
            "API", List.of("api", "endpoint", "http", "request", "response", "rest"),
            "DevOps", List.of("docker", "pipeline", "ci/cd", "deploy", "build", "kubernetes"),
            "Cloud", List.of("aws", "azure", "gcp", "cloud", "s3"),
            "Security", List.of("security", "auth", "permission", "token", "vulnerability", "ssl"));
    private static final List<String> CATEGORY_ORDER = List.of("Security", "Database", "API", "Backend", "Frontend", "DevOps", "Cloud");

    @Override public String name() { return "heuristic-fallback"; }

    @Override
    public Analysis analyze(String description) {
        String text = Objects.requireNonNull(description, "description").toLowerCase(Locale.ROOT);
        String category = CATEGORY_ORDER.stream()
                .max(Comparator.comparingLong(c -> CATEGORY_TERMS.get(c).stream().filter(text::contains).count()))
                .filter(c -> CATEGORY_TERMS.get(c).stream().anyMatch(text::contains))
                .orElse("Other");
        String severity = classifySeverity(text);
        List<String> skills = extractSkills(text);
        Suggestions suggestions = suggestions(category, text);
        String explanation = "Keyword-rule estimate for category and severity; this is not an AI model result.";
        return new Analysis(category, severity, skills, explanation,
                suggestions.causes(), suggestions.steps(), suggestions.solutions(), name());
    }

    private String classifySeverity(String text) {
        if (containsAny(text, "production down", "data loss", "security breach", "all users", "critical outage")) return "CRITICAL";
        if (containsAny(text, "blocked", "cannot", "outage", "failure", "unavailable")) return "HIGH";
        if (containsAny(text, "slow", "intermittent", "degraded")) return "MEDIUM";
        return "LOW";
    }

    private List<String> extractSkills(String text) {
        LinkedHashSet<String> skills = new LinkedHashSet<>();
        String[][] dictionary = {
                {"spring", "Spring Boot"}, {"java", "Java"}, {"postgres", "PostgreSQL"},
                {"sql", "SQL"}, {"jdbc", "JDBC"}, {"mysql", "MySQL"},
                {"react", "React"}, {"javascript", "JavaScript"}, {"typescript", "TypeScript"},
                {"docker", "Docker"}, {"kubernetes", "Kubernetes"}, {"aws", "AWS"},
                {"azure", "Azure"}, {"gcp", "Google Cloud"}, {"api", "REST API"},
                {"auth", "Authentication"}, {"ssl", "TLS/SSL"}, {"redis", "Redis"}
        };
        for (String[] item : dictionary) if (text.contains(item[0])) skills.add(item[1]);
        if (text.contains("spring")) skills.add("Java");
        return List.copyOf(skills);
    }

    private Suggestions suggestions(String category, String text) {
        if (category.equals("Database")) return new Suggestions(
                List.of("Database endpoint, credentials, or network access may be incorrect", "The database may be unavailable or rejecting connections"),
                List.of("Check the database service and connection logs", "Verify host, port, database name, credentials, and firewall rules", "Confirm the JDBC driver and connection pool configuration"),
                List.of("Correct connection properties or credentials", "Restore database availability and add a connection regression test"));
        if (category.equals("API")) return new Suggestions(
                List.of("The route, request contract, or authorization may not match the client", "A downstream service may be failing"),
                List.of("Capture the request, response status, and correlation ID", "Check route mappings, payload validation, and authentication logs", "Inspect downstream dependency health"),
                List.of("Align the request and response contract", "Add coverage for the failing status and payload"));
        if (category.equals("Frontend")) return new Suggestions(
                List.of("A client-side state, browser compatibility, or cross-origin issue may be involved"),
                List.of("Reproduce in browser developer tools", "Inspect console errors, network requests, and response payloads", "Check recent UI and API contract changes"),
                List.of("Fix the failing component or request handling", "Add a UI regression test for the reported flow"));
        if (category.equals("DevOps") || category.equals("Cloud")) return new Suggestions(
                List.of("Deployment configuration, permissions, or runtime availability may be incorrect"),
                List.of("Inspect deployment and infrastructure events", "Compare environment variables and service health", "Verify resource permissions and network paths"),
                List.of("Correct infrastructure configuration and redeploy", "Add a deployment health check"));
        if (category.equals("Security")) return new Suggestions(
                List.of("An authentication, authorization, or certificate policy may be rejecting the operation"),
                List.of("Review security audit logs and the exact denial reason", "Verify token claims, permission scope, and certificate validity", "Reproduce using a least-privileged test account"),
                List.of("Correct the policy or credential lifecycle", "Add a security regression test"));
        if (category.equals("Backend")) return new Suggestions(
                List.of("A service dependency or application configuration may be failing"),
                List.of("Capture the exception and request context", "Inspect service logs and recent configuration changes", "Verify dependency health and timeout settings"),
                List.of("Fix the failing service path", "Add a regression test for the exception or dependency failure"));
        return new Suggestions(
                List.of("The report does not contain enough technical detail to identify a likely cause"),
                List.of("Collect the exact error, expected and actual behavior, and reproduction steps", "Check relevant logs and recent changes"),
                List.of("Add diagnostic detail before selecting a solution"));
    }

    private boolean containsAny(String text, String... terms) {
        return Arrays.stream(terms).anyMatch(text::contains);
    }
    private record Suggestions(List<String> causes, List<String> steps, List<String> solutions) {}
}
