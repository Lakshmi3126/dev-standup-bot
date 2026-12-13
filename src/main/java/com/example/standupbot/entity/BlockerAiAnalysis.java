package com.example.standupbot.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "blocker_ai_analysis", indexes =
        @Index(name = "idx_blocker_ai_analysis_blocker", columnList = "blocker_id, analyzed_at"))
public class BlockerAiAnalysis {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "blocker_id", nullable = false) private Long blockerId;
    @Column(nullable = false, length = 30) private String category;
    @Column(nullable = false, length = 20) private String severity;
    @Column(name = "required_skills", columnDefinition = "TEXT") private String requiredSkills;
    @Column(columnDefinition = "TEXT") private String explanation;
    @Column(name = "possible_causes", columnDefinition = "TEXT") private String possibleCauses;
    @Column(name = "debugging_steps", columnDefinition = "TEXT") private String debuggingSteps;
    @Column(name = "possible_solutions", columnDefinition = "TEXT") private String possibleSolutions;
    @Column(name = "analyzed_at", nullable = false) private Instant analyzedAt;
    @Column(name = "provider_name", nullable = false, length = 100) private String providerName;
    @Column(name = "source_description", columnDefinition = "TEXT") private String sourceDescription;
    public Long getId(){return id;} public Long getBlockerId(){return blockerId;} public void setBlockerId(Long v){blockerId=v;}
    public String getCategory(){return category;} public void setCategory(String v){category=v;} public String getSeverity(){return severity;} public void setSeverity(String v){severity=v;}
    public String getRequiredSkills(){return requiredSkills;} public void setRequiredSkills(String v){requiredSkills=v;} public String getExplanation(){return explanation;} public void setExplanation(String v){explanation=v;}
    public String getPossibleCauses(){return possibleCauses;} public void setPossibleCauses(String v){possibleCauses=v;} public String getDebuggingSteps(){return debuggingSteps;} public void setDebuggingSteps(String v){debuggingSteps=v;}
    public String getPossibleSolutions(){return possibleSolutions;} public void setPossibleSolutions(String v){possibleSolutions=v;} public Instant getAnalyzedAt(){return analyzedAt;} public void setAnalyzedAt(Instant v){analyzedAt=v;}
    public String getProviderName(){return providerName;} public void setProviderName(String v){providerName=v;}
    public String getSourceDescription(){return sourceDescription;} public void setSourceDescription(String v){sourceDescription=v;}
}
