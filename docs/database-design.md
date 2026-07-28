# MVP 数据库设计

| 表 | 作用 |
| --- | --- |
| `project` | 项目及技术栈、部署环境配置 |
| `agent` | Agent 能力、连接类型与实时状态 |
| `project_task` | 任务树、负责人、状态、风险、进度 |
| `task_execution` | 一次 Agent 或人工执行的输入、输出与日志 |
| `task_file_change` | 文件、变更说明、原因和风险 |
| `task_review` | 质量评分、业务风险和发布建议 |
| `task_test_report` | 编译、测试、构建结果 |
| `release_record` | 审批、备份、迁移、部署和健康检查 |
| `project_memory` | 架构、规范、历史问题和部署经验 |
| `operation_log` | 任务流转与审批审计 |

`project_task.status` 的可选值：`PENDING_PLANNING`、`PLANNED`、`DEVELOPING`、`TESTING`、`REVIEWING`、`PENDING_RELEASE`、`DONE`。
