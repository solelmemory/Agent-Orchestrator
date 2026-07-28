# 项目记忆：教学辅助系统

## 技术架构

- 前端：Vue 3、TypeScript、Element Plus、ECharts
- 后端：Spring Boot、Java 21、MySQL
- 当前阶段：第五阶段已基本完成，第六阶段真实外部模型试点尚未开始。

## 开发规范

- 任务状态只能通过流程控制器推进，Agent 不能直接改变生产发布状态。
- 数据库变更必须以 Migration SQL 形式保存，并在发布前关联备份记录。
- Release Agent 只能在人工审批后执行部署动作。
- ExternalMcpLlmProvider 当前仍为受控占位；Coding、Test、Release 不允许外部调用。

## 部署约束

- 开发、测试、预发布、生产环境必须隔离。
- 生产环境禁止由 Coding Agent 直接修改。
- 发布后必须记录服务状态、健康检查结果和回滚信息。
