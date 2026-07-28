# 第五阶段：受限 MCP 试点

Planner / Review 已具备外部调用抽象，但真实外部网络调用尚未启用。Coding 仅输出补丁提案；Apply 为禁用占位。所有请求在发送前由敏感内容策略阻断，审计仅保存脱敏摘要和哈希。

外部调用前置条件：`agent.llm.enabled=true`、provider 为 `external-mcp`、endpoint 非空、环境变量 `AGENT_MCP_API_KEY` 存在、输入未命中敏感规则。任何条件不满足均回退到本地 Mock。
