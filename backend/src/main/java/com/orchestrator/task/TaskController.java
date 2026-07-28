package com.orchestrator.task;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskStore store;
    public TaskController(TaskStore store) { this.store = store; }

    @GetMapping public List<Map<String, Object>> list() { return store.list(); }
    @GetMapping("/{id}") public Map<String, Object> get(@PathVariable long id) { return store.get(id); }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@Valid @RequestBody CreateTaskRequest request) {
        return store.create(request.name(), request.agent(), request.riskLevel(), request.parentId(), "TODO");
    }

    @PatchMapping("/{id}/status")
    public Map<String, Object> transition(@PathVariable long id, @RequestBody StatusRequest request) {
        return store.transition(id, request.status());
    }

    public record CreateTaskRequest(@NotBlank String name, String agent, String riskLevel, Long parentId) {}
    public record StatusRequest(@NotBlank String status) {}
}
