package com.example.standupbot.intelligence;
import java.util.*;
public interface BlockerAnalysisProvider {
    Analysis analyze(String description);
    String name();

    record Analysis(String category, String severity, List<String> requiredSkills,
            String explanation, List<String> causes, List<String> debuggingSteps,
            List<String> solutions, String providerName) {
        public Analysis(String category, String severity, List<String> requiredSkills,
                String explanation, List<String> causes, List<String> debuggingSteps,
                List<String> solutions) {
            this(category, severity, requiredSkills, explanation, causes, debuggingSteps, solutions, null);
        }
    }
}
