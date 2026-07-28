# 第四阶段：受控 LLM / MCP 设计

## 当前架构

任务由 `AgentOrchestrationService` 调度：Planner、Coding、Test、Review、Release Checklist 均写入 `agent-artifacts/task-{id}` 与任务 Timeline。Test 只运行本地配置命令，Release 仅生成清单。

## LLM 接入范围

- Planner：可生成更完整的方案和任务树，仅写 `plan.md`。
- Coding：可生成文件修改建议，仅写 `coding-proposal.md`。
- Review：可解释 diff 和风险，仅写 `review-report.md`。
- Test：禁止 LLM；继续执行本地 Maven/NPM 命令。
- Release：禁止 LLM 自动发布；保持人工审批锁定。

## Provider 与 MCP Endpoint

`LlmProvider` 提供 `generatePlan`、`generateCodingProposal`、`generateReview`。默认 `LocalMockLlmProvider`。`ExternalMcpLlmProvider` 只读取 endpoint/model/timeout 与环境变量 `AGENT_LLM_API_KEY`，不保存、不记录密钥；无 endpoint 或调用失败时由 Gateway 回退到本地 Mock。

MCP Endpoint 未来只接受脱敏的 `capability`、`prompt` 和只读上下文，返回建议文本；不会暴露文件写入、Shell、SQL、Git push 或部署工具。

## 安全边界

外部请求必经 `SensitiveDataSanitizer`：密码、API Key、Token、Cookie、私钥、`.env`、生产配置敏感字段、IPv4 地址与常见隐私字段会替换为 `[REDACTED]`。执行权限分级：LLM=建议、Test=白名单命令、Release=人工审批；没有外部模型能够写源码或发布。

## 后续路线

先部署只读 MCP Endpoint、配置环境变量密钥、完成审计与回归测试；最后才考虑人工开启受控 apply 模式。生产发布保持独立审批流程。
