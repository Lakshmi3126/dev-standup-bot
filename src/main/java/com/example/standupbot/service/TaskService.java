package com.example.standupbot.service;

import com.example.standupbot.dto.CreateTaskRequest;
import com.example.standupbot.dto.TaskResponse;
import com.example.standupbot.dto.UpdateTaskRequest;
import com.example.standupbot.entity.*;
import com.example.standupbot.exception.ResourceNotFoundException;
import com.example.standupbot.exception.TeamMemberMismatchException;
import com.example.standupbot.repository.MemberRepository;
import com.example.standupbot.repository.TaskRepository;
import com.example.standupbot.repository.TeamRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TeamRepository teamRepository;
    private final MemberRepository memberRepository;

    public TaskService(
            TaskRepository taskRepository,
            TeamRepository teamRepository,
            MemberRepository memberRepository) {

        this.taskRepository = taskRepository;
        this.teamRepository = teamRepository;
        this.memberRepository = memberRepository;
    }

    // CREATE TASK
    @Transactional
    public TaskResponse createTask(
            Long teamId,
            CreateTaskRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Team not found with id: " + teamId));

        Member member = getTeamMember(
                teamId,
                request.getAssignedMemberId());

        Task task = new Task();
        task.setTeam(team);
        task.setAssignedMember(member);
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());

        task.setPriority(
                request.getPriority() != null
                        ? request.getPriority()
                        : TaskPriority.MEDIUM);

        task.setStatus(TaskStatus.TODO);
        task.setDueDate(request.getDueDate());

        return toResponse(taskRepository.save(task));
    }

    // GET ALL TASKS OF A TEAM
    @Transactional(readOnly = true)
    public List<TaskResponse> getTeamTasks(Long teamId) {

        validateTeamExists(teamId);

        return taskRepository.findByTeamId(teamId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // GET ONE TASK
    @Transactional(readOnly = true)
    public TaskResponse getTaskById(Long teamId, Long taskId) {

        Task task = taskRepository
                .findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Task not found with id: " + taskId));

        return toResponse(task);
    }

    // UPDATE TASK AND SUPPORT REASSIGNMENT
    @Transactional
    public TaskResponse updateTask(
            Long teamId,
            Long taskId,
            UpdateTaskRequest request) {

        Task task = taskRepository
                .findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Task not found with id: " + taskId));

        // Verify the new assignee belongs to the same team.
        Member member = getTeamMember(
                teamId,
                request.getAssignedMemberId());

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setAssignedMember(member);
        task.setPriority(request.getPriority());
        task.setStatus(request.getStatus());
        task.setDueDate(request.getDueDate());

        return toResponse(taskRepository.save(task));
    }

    // GET TASKS ASSIGNED TO A PARTICULAR MEMBER
    @Transactional(readOnly = true)
    public List<TaskResponse> getMemberTasks(
            Long teamId,
            Long memberId) {

        getTeamMember(teamId, memberId);

        return taskRepository
                .findByTeamIdAndAssignedMemberId(teamId, memberId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    // DELETE TASK
    @Transactional
    public void deleteTask(Long teamId, Long taskId) {

        Task task = taskRepository
                .findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Task not found with id: " + taskId));

        taskRepository.delete(task);
    }

    // VALIDATE TEAM MEMBER
    private Member getTeamMember(Long teamId, Long memberId) {

        return memberRepository
                .findByIdAndTeamId(memberId, teamId)
                .orElseThrow(() ->
                        new TeamMemberMismatchException(
                                "Member " + memberId
                                        + " does not belong to team "
                                        + teamId));
    }

    // VALIDATE TEAM
    private void validateTeamExists(Long teamId) {

        if (!teamRepository.existsById(teamId)) {
            throw new ResourceNotFoundException(
                    "Team not found with id: " + teamId);
        }
    }

    // ENTITY -> RESPONSE DTO
    private TaskResponse toResponse(Task task) {

        TaskResponse response = new TaskResponse();

        response.setId(task.getId());
        response.setTeamId(task.getTeam().getId());
        response.setAssignedMemberId(
                task.getAssignedMember().getId());
        response.setAssignedMemberName(
                task.getAssignedMember().getName());
        response.setTitle(task.getTitle());
        response.setDescription(task.getDescription());
        response.setPriority(task.getPriority());
        response.setStatus(task.getStatus());
        response.setDueDate(task.getDueDate());
        response.setCreatedAt(task.getCreatedAt());
        response.setUpdatedAt(task.getUpdatedAt());

        return response;
    }
}