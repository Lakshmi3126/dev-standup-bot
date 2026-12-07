package com.example.standupbot.controller;

import com.example.standupbot.dto.CreateTaskRequest;
import com.example.standupbot.dto.TaskResponse;
import com.example.standupbot.dto.UpdateTaskRequest;
import com.example.standupbot.service.TaskService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // CREATE TASK
    @PostMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<TaskResponse> createTask(
            @PathVariable Long teamId,
            @Valid @RequestBody CreateTaskRequest request) {

        TaskResponse response = taskService.createTask(teamId, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET ALL TASKS OF A TEAM
    @GetMapping("/api/teams/{teamId}/tasks")
    public ResponseEntity<List<TaskResponse>> getTeamTasks(
            @PathVariable Long teamId) {

        return ResponseEntity.ok(taskService.getTeamTasks(teamId));
    }

    // GET ONE TASK
    @GetMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<TaskResponse> getTaskById(
            @PathVariable Long teamId,
            @PathVariable Long taskId) {

        return ResponseEntity.ok(taskService.getTaskById(teamId, taskId));
    }

    // UPDATE OR REASSIGN TASK
    @PutMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable Long teamId,
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateTaskRequest request) {

        return ResponseEntity.ok(
                taskService.updateTask(teamId, taskId, request));
    }

    // DELETE TASK
    @DeleteMapping("/api/teams/{teamId}/tasks/{taskId}")
    public ResponseEntity<Void> deleteTask(
            @PathVariable Long teamId,
            @PathVariable Long taskId) {

        taskService.deleteTask(teamId, taskId);
        return ResponseEntity.noContent().build();
    }

    // GET TASKS ASSIGNED TO A MEMBER
    @GetMapping("/api/teams/{teamId}/members/{memberId}/tasks")
    public ResponseEntity<List<TaskResponse>> getMemberTasks(
            @PathVariable Long teamId,
            @PathVariable Long memberId) {

        return ResponseEntity.ok(
                taskService.getMemberTasks(teamId, memberId));
    }
}