package com.example.standupbot.repository;
import com.example.standupbot.entity.BlockerAiAnalysis; import java.util.*; import org.springframework.data.jpa.repository.JpaRepository;
public interface BlockerAiAnalysisRepository extends JpaRepository<BlockerAiAnalysis,Long>{List<BlockerAiAnalysis> findByBlockerIdOrderByAnalyzedAtDesc(Long blockerId); Optional<BlockerAiAnalysis> findTopByBlockerIdOrderByAnalyzedAtDesc(Long blockerId);}
