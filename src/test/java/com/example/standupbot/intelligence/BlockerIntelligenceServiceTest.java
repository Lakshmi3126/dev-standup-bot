package com.example.standupbot.intelligence;

import com.example.standupbot.entity.*;
import com.example.standupbot.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BlockerIntelligenceServiceTest {
 @Mock BlockerRepository blockers; @Mock StandupRepository standups; @Mock BlockerAiAnalysisRepository analyses;
 @Test void heuristicClassifiesDatabaseAndSeverityAndSkills(){var a=new HeuristicBlockerAnalysisProvider().analyze("Spring Boot cannot connect to PostgreSQL via JDBC");assertEquals("Database",a.category());assertEquals("HIGH",a.severity());assertTrue(a.requiredSkills().containsAll(List.of("Java","Spring Boot","PostgreSQL","JDBC")));assertTrue(a.explanation().contains("not an AI model"));}
 @Test void recommendationsRankBySkillMatchAndAdjustForWorkload(){Blocker b=new Blocker();b.setId(7L);b.setStandupId(3L);b.setDescription("PostgreSQL JDBC connection failure");when(blockers.findById(7L)).thenReturn(Optional.of(b));Standup standup=new Standup();standup.setTeamId(2L);when(standups.findById(3L)).thenReturn(Optional.of(standup));BlockerAiAnalysis analysis=new BlockerAiAnalysis();analysis.setRequiredSkills("PostgreSQL\nJDBC");when(analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(7L)).thenReturn(Optional.of(analysis));MemberSkillsDirectory directory=id->List.of(new MemberSkillsDirectory.MemberSkills(10L,"Exact",List.of("PostgreSQL","JDBC"),0),new MemberSkillsDirectory.MemberSkills(11L,"Busy",List.of("PostgreSQL","JDBC"),5),new MemberSkillsDirectory.MemberSkills(12L,"Partial",List.of("PostgreSQL"),0));var service=new BlockerIntelligenceService(blockers,standups,analyses,mock(BlockerCommentRepository.class),new HeuristicBlockerAnalysisProvider(),directory,Clock.systemUTC());var ranked=service.recommendations(2L,7L);assertEquals(3,ranked.size());assertEquals(10L,ranked.get(0).memberId());assertTrue(ranked.get(0).skillMatchScore()>ranked.get(1).skillMatchScore());assertEquals(12L,ranked.get(2).memberId());}
 @Test void noSkillsIntegrationProducesNoInventedRecommendations(){Blocker b=new Blocker();b.setId(7L);b.setStandupId(3L);when(blockers.findById(7L)).thenReturn(Optional.of(b));Standup s=new Standup();s.setTeamId(2L);when(standups.findById(3L)).thenReturn(Optional.of(s));BlockerAiAnalysis a=new BlockerAiAnalysis();a.setRequiredSkills("Spring Boot");when(analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(7L)).thenReturn(Optional.of(a));var service=new BlockerIntelligenceService(blockers,standups,analyses,mock(BlockerCommentRepository.class),new HeuristicBlockerAnalysisProvider(),id->List.of(new MemberSkillsDirectory.MemberSkills(10L,"Developer",List.of(),null)),Clock.systemUTC());assertTrue(service.recommendations(2L,7L).isEmpty());}

 @Test void analysisPersistsStructuredTroubleshooting(){Blocker b=new Blocker();b.setId(7L);b.setDescription("Spring Boot cannot connect to PostgreSQL");when(blockers.findById(7L)).thenReturn(Optional.of(b));when(analyses.save(any())).thenAnswer(inv->inv.getArgument(0));var service=new BlockerIntelligenceService(blockers,standups,analyses,mock(BlockerCommentRepository.class),new HeuristicBlockerAnalysisProvider(),id->List.of(),Clock.systemUTC());var result=service.analyze(7L);assertEquals("heuristic-fallback",result.provider());assertFalse(result.possibleCauses().isEmpty());assertTrue(result.debuggingSteps().stream().anyMatch(s->s.contains("connection")));verify(analyses).save(any(BlockerAiAnalysis.class));}

 @Test void unchangedDescriptionReturnsPreviousAnalysisWithoutDuplicating(){Blocker b=new Blocker();b.setId(7L);b.setDescription("same report");when(blockers.findById(7L)).thenReturn(Optional.of(b));BlockerAiAnalysis existing=new BlockerAiAnalysis();existing.setBlockerId(7L);existing.setSourceDescription("same report");existing.setProviderName("gemini:gemini-3.8-flash");existing.setCategory("Other");existing.setSeverity("LOW");existing.setAnalyzedAt(Instant.now());when(analyses.findTopByBlockerIdOrderByAnalyzedAtDesc(7L)).thenReturn(Optional.of(existing));var service=new BlockerIntelligenceService(blockers,standups,analyses,mock(BlockerCommentRepository.class),new HeuristicBlockerAnalysisProvider(),id->List.of(),Clock.systemUTC());var result=service.analyze(7L);assertEquals("gemini:gemini-3.8-flash",result.provider());verify(analyses,never()).save(any());}

 @Test void similarBlockersUseDescriptionSimilarityWithinTheTeam(){Blocker source=new Blocker();source.setId(7L);source.setStandupId(3L);source.setDescription("PostgreSQL JDBC connection failure");Blocker close=new Blocker();close.setId(8L);close.setDescription("PostgreSQL JDBC connection timeout");Blocker unrelated=new Blocker();unrelated.setId(9L);unrelated.setDescription("CSS button color issue");when(blockers.findById(7L)).thenReturn(Optional.of(source));Standup standup=new Standup();standup.setTeamId(2L);when(standups.findById(3L)).thenReturn(Optional.of(standup));when(blockers.findByTeamIdOrderByLastReportedAtDesc(2L)).thenReturn(List.of(source,close,unrelated));var service=new BlockerIntelligenceService(blockers,standups,analyses,mock(BlockerCommentRepository.class),new HeuristicBlockerAnalysisProvider(),id->List.of(),Clock.systemUTC());var similar=service.similar(7L);assertEquals(1,similar.size());assertEquals(8L,similar.get(0).blockerId());assertTrue(similar.get(0).similarityScore()>0.2);}
}


