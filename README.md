# Agent Orchestrator

AI 软件研发管理平台，覆盖任务编排、Agent 执行、测试、审核、产物与人工发布控制。

当前阶段：第五阶段已基本完成，第六阶段真实外部模型试点尚未开始。

## 启动

```powershell
# 后端：默认 H2 演示模式，端口 8081
cd backend
mvn spring-boot:run

# 前端：端口以 vite.config.ts 为准（当前为 5173）
cd frontend
npm install
npm run dev
```

后端 API 默认地址为 `http://localhost:8081/api`。该端口属于本项目配置，不应与其他项目的 8080 混淆。

## 安全边界

- 外部 LLM/MCP 默认关闭；`ExternalMcpLlmProvider` 仍为受控占位。
- Coding Agent 仅生成 proposal，不会自动修改源码。
- Apply 为禁用占位，Release 为人工锁定。
- MCP Endpoint 凭据使用 `AGENT_MCP_API_KEY` 环境变量；未来 OpenAI-compatible Provider 如实现，使用 `OPENAI_API_KEY`。
