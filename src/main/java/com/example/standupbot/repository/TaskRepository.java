package com.example.standupbot.repository;

import com.example.standupbot.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {

    // Retrieve all tasks belonging to a team.
    List<Task> findByTeamId(Long teamId);

    // Retrieve a particular task only if it belongs to the team.
    Optional<Task> findByIdAndTeamId(Long taskId, Long teamId);

    // Retrieve all tasks assigned to a particular team member.
    List<Task> findByTeamIdAndAssignedMemberId(
            Long teamId,
            Long memberId
    );
}