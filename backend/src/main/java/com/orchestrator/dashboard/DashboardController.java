package com.orchestrator.dashboard;

import com.orchestrator.agent.AgentOrchestrationService;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "http://localhost:5173")
@RequestMapping("/api")
public class DashboardController {
    private final AgentOrchestrationService agents;
    public DashboardController(AgentOrchestrationService agents) { this.agents = agents; }
    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return Map.of(
            "project", Map.of("name", "教学辅助系统", "progress", 80, "releaseStatus", "待人工确认"),
            "summary", Map.of("total", 12, "done", 8, "running", 2, "risk", 1),
            "agents", agentView(),
            "changes", List.of(Map.of("name", "frontend", "value", 5), Map.of("name", "backend", "value", 4), Map.of("name", "database", "value", 2))
        );
    }
    private List<Map<String, Object>> agentView() {
        Map<String, String> states = agents.states();
        return List.of(agent("PLANNER", "Planner Agent", "任务拆解与技术方案", states), agent("CODING", "Coding Agent", "开发区变更提案", states), agent("TEST", "Test Agent", "执行 Maven/NPM 测试", states), agent("REVIEW", "Review Agent", "代码与业务风险审核", states), Map.of("code", "RELEASE", "name", "Release Agent", "status", "LOCKED", "detail", "需人工审批"));
    }
    private Map<String, Object> agent(String code, String name, String detail, Map<String, String> states) { return Map.of("code", code, "name", name, "status", states.getOrDefault(code, "IDLE"), "detail", detail); }
}
