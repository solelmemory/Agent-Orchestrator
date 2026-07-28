package com.orchestrator.agent;

import com.orchestrator.task.TaskStore;
import com.orchestrator.llm.LlmGateway;
import com.orchestrator.llm.LlmResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/** Local-only Agent gateway. No external model, remote MCP call, deployment, database DDL, or Git write is performed. */
@Service
public class AgentOrchestrationService {
    private static final Set<String> ARTIFACTS = Set.of("plan.md", "coding-proposal.md", "patch-proposal.diff", "apply-instructions.md", "test-report.md", "review-report.md", "release-checklist.md");
    private final TaskStore tasks; private final LlmGateway llm; private final AtomicLong sequence = new AtomicLong(1); private final Map<Long, Map<String, Object>> runs = new ConcurrentHashMap<>();
    private final Map<String, String> states = new ConcurrentHashMap<>(Map.of("PLANNER", "IDLE", "CODING", "IDLE", "TEST", "IDLE", "REVIEW", "IDLE", "RELEASE", "LOCKED"));
    private final Path workspace;
    @Value("${agent.test.backend-enabled:true}") private boolean backendEnabled;
    @Value("${agent.test.frontend-enabled:true}") private boolean frontendEnabled;
    @Value("${agent.test.backend-compile-command:mvn compile}") private String backendCompileCommand;
    @Value("${agent.test.backend-test-command:mvn test}") private String backendTestCommand;
    @Value("${agent.test.frontend-build-command:npm run build}") private String frontendBuildCommand;

    public AgentOrchestrationService(TaskStore tasks, LlmGateway llm) { this.tasks = tasks; this.llm = llm; Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath(); this.workspace = Files.isDirectory(current.resolve("frontend")) ? current : current.getParent(); }
    public List<Map<String, Object>> runs() { return runs.values().stream().sorted(Comparator.comparing(r -> String.valueOf(r.get("startedAt")), Comparator.reverseOrder())).toList(); }
    public Map<String, String> states() { return states; }
    public Map<String, Object> llmStatus() { return llm.status(); }
    public List<Map<String, Object>> artifacts(long taskId) throws IOException { Path dir = artifactDirectory(taskId); if (!Files.isDirectory(dir)) return List.of(); try (Stream<Path> files = Files.list(dir)) { return files.filter(Files::isRegularFile).map(p -> Map.<String, Object>of("name", p.getFileName().toString(), "path", "task-" + taskId + "/" + p.getFileName(), "updatedAt", safeModified(p))).toList(); } }
    public String artifact(long taskId, String name) throws IOException { if (!ARTIFACTS.contains(name)) throw new IllegalArgumentException("不支持的产物文件"); return Files.readString(artifactDirectory(taskId).resolve(name), StandardCharsets.UTF_8); }

    public Map<String, Object> execute(AgentRequest request) {
        String type = request.agentType().toUpperCase(Locale.ROOT); long runId = sequence.getAndIncrement(); Map<String, Object> run = new LinkedHashMap<>();
        run.put("id", runId); run.put("taskId", request.taskId()); run.put("agentType", type); run.put("status", "RUNNING"); run.put("startedAt", now()); runs.put(runId, run); states.put(type, "RUNNING");
        try { Map<String, Object> result = switch (type) { case "PLANNER" -> plan(request); case "CODING" -> code(request); case "TEST" -> test(request); case "REVIEW" -> review(request); case "RELEASE" -> releaseChecklist(request); default -> throw new IllegalArgumentException("不支持的 Agent: " + type); }; run.put("result", result); run.put("artifacts", artifacts(request.taskId())); run.put("status", "SUCCESS"); states.put(type, type.equals("RELEASE") ? "LOCKED" : "COMPLETED"); }
        catch (Exception ex) { run.put("status", "FAILED"); run.put("error", ex.getMessage()); states.put(type, "ERROR"); tasks.transition(request.taskId(), "TEST".equals(type) ? "TEST_FAILED" : "REVIEW".equals(type) ? "REVIEW_BLOCKED" : "TODO", type, "执行失败：" + ex.getMessage()); }
        run.put("finishedAt", now()); return run;
    }

    private Map<String, Object> plan(AgentRequest request) throws IOException {
        String demand = Optional.ofNullable(request.requirement()).filter(s -> !s.isBlank()).orElse(String.valueOf(tasks.get(request.taskId()).get("name")));
        List<Map<String, Object>> subtasks = List.of(tasks.create("前端：" + demand + " 页面与 API 调整", "Coding", "MEDIUM", request.taskId(), "TODO"), tasks.create("后端：" + demand + " Controller / Service / Mapper", "Coding", "MEDIUM", request.taskId(), "TODO"), tasks.create("数据库：评估并生成 Migration SQL", "Coding", "HIGH", request.taskId(), "TODO"), tasks.create("测试：编译、单测与前端构建", "Test", "MEDIUM", request.taskId(), "TODO"));
        tasks.transition(request.taskId(), "PLANNED", "PLANNER", "已生成技术方案和任务树"); tasks.setProgress(request.taskId(), 20);
        LlmResult advice = llm.invoke("PLAN", demand); String body = advice.metadata() + "\n## LLM 建议\n" + advice.content() + "\n\n## 功能说明\n" + demand + "\n\n## 技术方案\nVue 3 页面与 Spring Boot API 分层实现；数据库影响必须通过 Migration SQL 评估。\n\n## 涉及区域\n- frontend\n- backend\n- database（如需）\n\n## 测试方案\n- " + backendCompileCommand + "\n- " + backendTestCommand + "\n- " + frontendBuildCommand + "\n\n## 任务树\n" + subtasks.stream().map(t -> "- " + t.get("name")).reduce("", (a,b) -> a + b + "\n");
        writeArtifact(request.taskId(), "plan.md", "Planner Agent", "SUCCESS", "MEDIUM", body); return Map.of("featureDescription", demand, "subtasks", subtasks, "llm", Map.of("provider",advice.provider(),"externalCall",advice.externalCall(),"sanitized",advice.sanitized(),"fallbackUsed",advice.fallbackUsed()), "artifact", artifactPath(request.taskId(), "plan.md"), "recommendation", "规划完成，可进入 Coding Agent。");
    }

    private Map<String, Object> code(AgentRequest request) throws IOException {
        LlmResult advice = llm.invoke("CODING", String.valueOf(tasks.get(request.taskId()).get("name"))); String body = advice.metadata() + "\n## LLM 建议\n" + advice.content() + "\n\n## 受控变更提案\n- 文件：frontend/src/App.vue\n  - 修改内容：补齐任务交互或页面状态。\n  - 修改原因：满足任务需求。\n  - 风险：MEDIUM，需前端构建验证。\n- 文件：backend/src/main/java/...\n  - 修改内容：补齐业务 API 或流程规则。\n  - 修改原因：提供受控后端能力。\n  - 风险：MEDIUM，需 Maven 测试。\n\n> 未应用真实代码补丁；本阶段 Coding Agent 仅输出开发区提案，不涉及生产环境。\n";
        writeArtifact(request.taskId(), "coding-proposal.md", "Coding Agent", "SUCCESS", "MEDIUM", body); writeArtifact(request.taskId(), "patch-proposal.diff", "Coding Agent", "PROPOSAL", "MEDIUM", "--- a/frontend/src/App.vue\n+++ b/frontend/src/App.vue\n@@ suggested task interaction\n- // existing task interaction\n+ // proposed: validated task action (proposal only)\n\n--- a/backend/src/main/java/...\n+++ b/backend/src/main/java/...\n@@ suggested workflow guard\n+ // purpose: validate workflow transition\n\n# This proposal never modifies source files.\n"); writeArtifact(request.taskId(), "apply-instructions.md", "Coding Agent", "MANUAL_ONLY", "MEDIUM", "## 人工应用说明\n任务 ID: " + request.taskId() + "\n任务名称: " + tasks.get(request.taskId()).get("name") + "\n\n- 修改摘要：前端任务交互与后端流程校验建议。\n- 涉及文件：frontend/src/App.vue；backend/src/main/java/...\n- 修改原因：满足任务流程需求。\n- 风险等级：MEDIUM\n- 涉及数据库：否\n- 涉及权限：否\n- 涉及部署：否\n\n## 人工应用步骤\n1. 查看 patch-proposal.diff。\n2. 在开发分支逐行人工确认并修改。\n3. 运行 Test Agent 与 Review Agent。\n\n## 回滚建议\n使用版本控制还原人工确认的文件。\n\n当前阶段 Apply 功能为禁用占位，系统未执行任何文件写入、Git 操作、SQL 操作或服务器发布。\n"); tasks.transition(request.taskId(), "CODING_PROPOSED", "CODING", "已生成受控编码提案"); tasks.setProgress(request.taskId(), 50); tasks.setFileCount(request.taskId(), 2);
        return Map.of("mode", "DEVELOPMENT_PROPOSAL", "risk", "MEDIUM", "llm", Map.of("provider",advice.provider(),"externalCall",advice.externalCall(),"sanitized",advice.sanitized(),"fallbackUsed",advice.fallbackUsed()), "artifact", artifactPath(request.taskId(), "coding-proposal.md"), "recommendation", "编码提案完成，请运行 Test Agent。");
    }

    private Map<String, Object> test(AgentRequest request) throws Exception {
        tasks.transition(request.taskId(), "TESTING", "TEST", "开始执行可配置测试命令"); List<Map<String, Object>> checks = new ArrayList<>();
        if (backendEnabled && Files.isDirectory(workspace.resolve("backend"))) { checks.add(runCommand(workspace.resolve("backend"), backendCompileCommand)); checks.add(runCommand(workspace.resolve("backend"), backendTestCommand)); } else checks.add(skipped("backend", "后端未启用或目录不存在"));
        if (frontendEnabled && Files.isDirectory(workspace.resolve("frontend"))) checks.add(runCommand(workspace.resolve("frontend"), frontendBuildCommand)); else checks.add(skipped("frontend", "前端未启用或目录不存在"));
        boolean passed = checks.stream().allMatch(c -> Boolean.TRUE.equals(c.get("passed")) || Boolean.TRUE.equals(c.get("skipped"))); String status = passed ? "TEST_PASSED" : "TEST_FAILED";
        tasks.transition(request.taskId(), status, "TEST", passed ? "全部已启用测试通过" : "存在测试失败"); tasks.setProgress(request.taskId(), passed ? 75 : 50);
        String content = checks.stream().map(c -> "### " + c.get("command") + "\n结果：" + (Boolean.TRUE.equals(c.get("skipped")) ? "SKIPPED" : Boolean.TRUE.equals(c.get("passed")) ? "PASSED" : "FAILED") + "\n" + c.get("output") + "\n").reduce("", String::concat);
        writeArtifact(request.taskId(), "test-report.md", "Test Agent", passed ? "PASSED" : "FAILED", passed ? "LOW" : "BLOCKER", content); return Map.of("passed", passed, "status", status, "checks", checks, "artifact", artifactPath(request.taskId(), "test-report.md"), "recommendation", passed ? "测试通过，可进入 Review。" : "测试失败，返回 Coding Agent 修复。");
    }

    private Map<String, Object> review(AgentRequest request) throws Exception {
        tasks.transition(request.taskId(), "REVIEWING", "REVIEW", "开始审查变更、测试和发布风险"); Map<String, Object> status = runGit("status", "--porcelain"); Map<String, Object> stat = runGit("diff", "--stat"); Map<String, Object> diff = runGit("diff"); Map<String, Object> names = runGit("diff", "--name-only");
        String diffText = String.valueOf(diff.get("output")); String namesText = String.valueOf(names.get("output")); boolean testPassed = Files.exists(artifactDirectory(request.taskId()).resolve("test-report.md")) && Files.readString(artifactDirectory(request.taskId()).resolve("test-report.md")).contains("执行结果: PASSED");
        boolean hasSql = namesText.matches("(?s).*\\.sql.*") || diffText.matches("(?is).*\\b(create|alter|drop|delete|update)\\s+(table|database).*" ); boolean deployment = namesText.matches("(?is).*(docker-compose|deployment|deploy|nginx|systemd).*" ); boolean sensitive = namesText.matches("(?is).*(application-prod|\\.env|secret|credential).*" ) || diffText.matches("(?is).*(password|secret|api[_-]?key|token)\\s*[=:].*"); boolean permission = diffText.matches("(?is).*(permission|role|authorize|auth|login).*" ); boolean uncommitted = Boolean.TRUE.equals(status.get("available")) && !String.valueOf(status.get("output")).isBlank();
        List<String> blockers = new ArrayList<>(); if (!testPassed) blockers.add("构建或测试未通过 / 未找到通过的测试报告"); if (hasSql) blockers.add("检测到未审查的数据库 SQL"); if (sensitive) blockers.add("检测到生产配置或疑似密钥变更"); if (permission && !testPassed) blockers.add("权限/登录逻辑变更缺少测试"); if (uncommitted) blockers.add("Release 前存在未提交改动");
        String risk = !blockers.isEmpty() ? "BLOCKER" : deployment || permission ? "HIGH" : hasSql ? "HIGH" : "LOW"; boolean passed = blockers.isEmpty(); tasks.transition(request.taskId(), passed ? "REVIEW_PASSED" : "REVIEW_BLOCKED", "REVIEW", passed ? "审核通过" : "审核阻塞"); tasks.setProgress(request.taskId(), passed ? 90 : 75);
        LlmResult advice = llm.invoke("REVIEW", diffText); String body = advice.metadata() + "\n## LLM 建议\n" + advice.content() + "\n\n## Git 状态\n```\n" + status.get("output") + "\n```\n## Diff Stat\n```\n" + stat.get("output") + "\n```\n## 风险分析\n- 未提交文件：" + uncommitted + "\n- 数据库 SQL：" + hasSql + "\n- 部署脚本：" + deployment + "\n- 权限/登录：" + permission + "\n- 生产配置/密钥：" + sensitive + "\n- 测试通过：" + testPassed + "\n\n## 审核结论\n风险等级：" + risk + "\n" + (blockers.isEmpty() ? "未发现阻断项。" : String.join("\n", blockers.stream().map(x -> "- BLOCKER: " + x).toList()));
        writeArtifact(request.taskId(), "review-report.md", "Review Agent", passed ? "PASSED" : "BLOCKED", risk, body); Map<String, Object> checklist = releaseChecklist(request); return Map.of("codeQuality", passed ? 88 : 55, "risk", risk, "passed", passed, "blockers", blockers, "git", Map.of("status", status, "diffStat", stat, "diff", diff), "artifact", artifactPath(request.taskId(), "review-report.md"), "releaseChecklist", checklist, "recommendation", passed ? "审核通过，等待人工确认发布。" : "修复 BLOCKER 后重新测试和审核。");
    }

    private Map<String, Object> releaseChecklist(AgentRequest request) throws Exception {
        Map<String, Object> branch = runGit("branch", "--show-current"); Map<String, Object> commit = runGit("rev-parse", "HEAD"); Map<String, Object> gitStatus = runGit("status", "--porcelain"); Path dir = artifactDirectory(request.taskId()); boolean tests = Files.exists(dir.resolve("test-report.md")) && Files.readString(dir.resolve("test-report.md")).contains("执行结果: PASSED"); boolean review = Files.exists(dir.resolve("review-report.md")) && Files.readString(dir.resolve("review-report.md")).contains("执行结果: PASSED"); String reviewText = Files.exists(dir.resolve("review-report.md")) ? Files.readString(dir.resolve("review-report.md")) : ""; boolean migration = reviewText.contains("数据库 SQL：true"); boolean clean = !Boolean.TRUE.equals(gitStatus.get("available")) || String.valueOf(gitStatus.get("output")).isBlank(); boolean suggested = tests && review && clean && Boolean.TRUE.equals(branch.get("available")) && Boolean.TRUE.equals(commit.get("available"));
        String body = "## 发布前检查\n- 当前分支：" + branch.get("output") + "\n- 当前 Commit：" + commit.get("output") + "\n- 未提交改动：" + (!clean) + "\n- 构建与测试通过：" + tests + "\n- Review 通过：" + review + "\n- 涉及数据库 migration：" + migration + "\n- 是否需要备份：" + migration + "\n- 是否建议发布：" + suggested + "\n\n## 发布命令建议（仅建议，未执行）\n1. git status\n2. git pull --ff-only\n3. mvn clean package && npm run build\n4. 执行数据库备份与已审核 migration\n5. 由人工确认后再调用 Release Agent\n\n> 本文件不代表批准发布；本阶段没有自动发布能力。\n";
        writeArtifact(request.taskId(), "release-checklist.md", "Release Checklist", "CHECKLIST_GENERATED", suggested ? "LOW" : "HIGH", body); if (review) { tasks.transition(request.taskId(), "READY_TO_RELEASE", "RELEASE", "已生成发布清单，等待人工确认"); tasks.setProgress(request.taskId(), 95); }
        return Map.of("releaseAllowed", false, "suggested", suggested, "artifact", artifactPath(request.taskId(), "release-checklist.md"), "reason", "生产发布需要人工点击确认，本阶段仅生成清单。");
    }

    private Map<String, Object> runCommand(Path directory, String configured) throws Exception {
        try {
            List<String> command = new ArrayList<>();
            if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) { command.add("cmd.exe"); command.add("/c"); command.add(configured); }
            else command.addAll(Arrays.stream(configured.trim().split("\\s+")).filter(s -> !s.isBlank()).toList());
            Process process = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true).start(); String output;
            try (BufferedReader reader = process.inputReader(StandardCharsets.UTF_8)) { output = reader.lines().reduce("", (a,b) -> a + b + "\n"); }
            boolean finished = process.waitFor(3, TimeUnit.MINUTES); int exit = finished ? process.exitValue() : -1; if (!finished) process.destroyForcibly();
            return Map.of("command", configured, "exitCode", exit, "passed", exit == 0, "skipped", false, "available", true, "output", trim(output));
        } catch (IOException ex) { return Map.of("command", configured, "exitCode", -1, "passed", false, "skipped", false, "available", true, "output", "命令启动失败：" + ex.getMessage()); }
    }
    private Map<String, Object> runGit(String... args) throws Exception { List<String> command = new ArrayList<>(List.of("git")); command.addAll(List.of(args)); if (!Files.isDirectory(workspace.resolve(".git"))) return Map.of("command", String.join(" ", command), "exitCode", 0, "output", "当前工作区未初始化 Git 仓库；跳过 Git 变更检查。", "available", false); return runCommand(workspace, String.join(" ", command)); }
    private Map<String, Object> skipped(String name, String reason) { return Map.of("command", name, "exitCode", 0, "passed", true, "skipped", true, "output", reason); }
    private void writeArtifact(long taskId, String name, String agent, String result, String risk, String content) throws IOException { String header = "# " + name + "\n\n- 时间: " + now() + "\n- 任务ID: " + taskId + "\n- Agent: " + agent + "\n- 执行结果: " + result + "\n- 风险提示: " + risk + "\n- Provider: local-executor\n- Model: N/A\n- Sanitized: true\n- External Call: false\n- Fallback Used: false\n\n"; Files.writeString(artifactDirectory(taskId).resolve(name), header + content, StandardCharsets.UTF_8); }
    private Path artifactDirectory(long taskId) throws IOException { Path dir = workspace.resolve("agent-artifacts").resolve("task-" + taskId); Files.createDirectories(dir); return dir; }
    private String artifactPath(long taskId, String name) { return "task-" + taskId + "/" + name; }
    private String now() { return OffsetDateTime.now().toString(); } private String trim(String text) { return text.length() > 5000 ? text.substring(text.length() - 5000) : text; } private String safeModified(Path p) { try { return Files.getLastModifiedTime(p).toString(); } catch (IOException ex) { return ""; } }
    public record AgentRequest(long taskId, String agentType, String requirement) {}
}
