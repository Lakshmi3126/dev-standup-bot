package com.example.standupbot.repository;
import com.example.standupbot.entity.BlockerComment; import java.util.List; import org.springframework.data.jpa.repository.JpaRepository;
public interface BlockerCommentRepository extends JpaRepository<BlockerComment,Long>{ List<BlockerComment> findByBlockerIdOrderByCreatedAtAsc(Long blockerId); }
