package com.example.standupbot.repository;
import com.example.standupbot.entity.BlockerHistory; import java.util.List; import org.springframework.data.jpa.repository.JpaRepository;
public interface BlockerHistoryRepository extends JpaRepository<BlockerHistory,Long>{ List<BlockerHistory> findByBlockerIdOrderByOccurredAtAsc(Long blockerId); }
