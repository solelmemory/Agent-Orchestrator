-- MySQL 8+ MVP schema. Execute only in a development database.
CREATE TABLE IF NOT EXISTS project (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(128) NOT NULL,
  tech_stack JSON NULL,
  deployment_config JSON NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS agent (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  code VARCHAR(32) NOT NULL UNIQUE,
  name VARCHAR(128) NOT NULL,
  agent_type VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL DEFAULT 'IDLE',
  connection_type VARCHAR(32) NOT NULL DEFAULT 'MOCK',
  capabilities_json JSON NULL,
  last_heartbeat_at DATETIME NULL,
  enabled TINYINT(1) NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS project_task (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  parent_id BIGINT NULL,
  task_no VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(255) NOT NULL,
  description TEXT NULL,
  task_type VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL,
  owner_agent_id BIGINT NULL,
  priority VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
  risk_level VARCHAR(16) NOT NULL DEFAULT 'LOW',
  progress INT NOT NULL DEFAULT 0,
  file_change_count INT NOT NULL DEFAULT 0,
  actual_start_time DATETIME NULL,
  actual_end_time DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_task_project FOREIGN KEY (project_id) REFERENCES project(id),
  CONSTRAINT fk_task_parent FOREIGN KEY (parent_id) REFERENCES project_task(id),
  CONSTRAINT fk_task_agent FOREIGN KEY (owner_agent_id) REFERENCES agent(id)
);

CREATE TABLE IF NOT EXISTS task_execution (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id BIGINT NOT NULL,
  agent_id BIGINT NULL,
  execution_type VARCHAR(32) NOT NULL,
  status VARCHAR(32) NOT NULL,
  input_snapshot JSON NULL,
  output_summary VARCHAR(1000) NULL,
  output_detail JSON NULL,
  started_at DATETIME NULL,
  finished_at DATETIME NULL,
  CONSTRAINT fk_execution_task FOREIGN KEY (task_id) REFERENCES project_task(id),
  CONSTRAINT fk_execution_agent FOREIGN KEY (agent_id) REFERENCES agent(id)
);

CREATE TABLE IF NOT EXISTS release_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  task_id BIGINT NULL,
  environment VARCHAR(16) NOT NULL,
  approval_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  approved_by VARCHAR(64) NULL,
  approved_at DATETIME NULL,
  migration_sql MEDIUMTEXT NULL,
  database_backup_ref VARCHAR(512) NULL,
  deployment_status VARCHAR(32) NULL,
  health_check_result JSON NULL,
  released_at DATETIME NULL,
  CONSTRAINT fk_release_project FOREIGN KEY (project_id) REFERENCES project(id),
  CONSTRAINT fk_release_task FOREIGN KEY (task_id) REFERENCES project_task(id)
);
