package com.orchestrator.agent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.MediaType;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api/agents")
public class AgentController {
    private final AgentOrchestrationService service;
    public AgentController(AgentOrchestrationService service) { this.service = service; }
    @PostMapping("/execute") public Map<String, Object> execute(@Valid @RequestBody ExecuteRequest request) { return service.execute(new AgentOrchestrationService.AgentRequest(request.taskId(), request.agentType(), request.requirement())); }
    @GetMapping("/runs") public List<Map<String, Object>> runs() { return service.runs(); }
    @GetMapping("/states") public Map<String, String> states() { return service.states(); }
    @GetMapping("/llm/status") public Map<String, Object> llmStatus() { return service.llmStatus(); }
    @GetMapping("/artifacts/{taskId}") public List<Map<String, Object>> artifacts(@PathVariable long taskId) throws Exception { return service.artifacts(taskId); }
    @GetMapping(value = "/artifacts/{taskId}/{name}", produces = MediaType.TEXT_MARKDOWN_VALUE) public String artifact(@PathVariable long taskId, @PathVariable String name) throws Exception { return service.artifact(taskId, name); }
    @PostMapping("/tasks/{taskId}/apply-proposal") public Map<String,Object> apply(@PathVariable long taskId) { return Map.of("applied",false,"taskId",taskId,"message","Apply is disabled in this phase. No files were modified."); }
    public record ExecuteRequest(@Positive long taskId, @NotBlank String agentType, String requirement) {}
}
