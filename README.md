# Agent Orchestrator MVP

AI 软件研发管理平台第一阶段：项目任务管理、Agent 状态管理、可视化 Dashboard 和流程控制。

## 启动

```powershell
# 后端（默认 H2 演示模式）
cd backend
mvn spring-boot:run

# 前端
cd frontend
npm install
npm run dev
```

前端默认访问 `http://localhost:5173`，后端 API 为 `http://localhost:8080/api`。

## MySQL

创建数据库 `agent_orchestrator` 后，使用 `mysql` Profile 启动：

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

请在 `backend/src/main/resources/application-mysql.yml` 配置数据库账号与密码。
