# 第六阶段：真实外部模型试点准备

当前阶段：第五阶段已基本完成，第六阶段真实外部模型试点尚未开始。

## 目标与前置条件

不能直接接真实 MCP：必须先用 Mock HTTP 服务验证合同、脱敏、审计与 fallback。真实试点仅允许 Planner 与 Review；Coding、Test、Release 禁止外部调用，Apply/Git/SQL/发布均禁止。

## Mock HTTP 合同

请求：`{ agent, taskId, model, prompt, metadata }`，仅传脱敏且截断的 prompt。响应：`{ content, model, usage: { inputTokens, outputTokens } }`。异常或格式不合法必须 fallback 到 LocalMock。

## 安全与审计

SensitiveDataSanitizer 必须在请求前执行，命中 .env、生产配置、私钥、token、password、cookie 或连接串时阻断。LlmAuditWriter 仅记录 host、哈希、脱敏预览、成功/fallback/耗时；不记录密钥、完整 endpoint 或原始 Prompt。

## 接入真实 Endpoint 前需提供

Endpoint host/path、认证 Header 规则、请求/响应样例、模型名、速率限制、Mock 验收结果及人工审批。
