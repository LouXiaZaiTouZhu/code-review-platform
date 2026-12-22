CREATE DATABASE IF NOT EXISTS code_guard DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE code_guard;

CREATE TABLE IF NOT EXISTS `user` (
                                      id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                      username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(100) NOT NULL,
    nickname VARCHAR(50),
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    ) COMMENT '用户表';

CREATE TABLE IF NOT EXISTS scan_task (
                                         id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                         user_id BIGINT,
                                         file_name VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/SUCCESS/FAILED',
    total_issues INT NOT NULL DEFAULT 0,
    error_msg VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finished_at DATETIME
    ) COMMENT '扫描任务表';

CREATE TABLE IF NOT EXISTS scan_issue (
                                          id BIGINT PRIMARY KEY AUTO_INCREMENT,
                                          task_id BIGINT NOT NULL,
                                          rule_id VARCHAR(50) NOT NULL,
    rule_name VARCHAR(100) NOT NULL,
    risk_level VARCHAR(20) NOT NULL,
    line INT NOT NULL DEFAULT 0,
    snippet VARCHAR(500),
    message VARCHAR(1000),
    ai_advice TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_task_id (task_id)
    ) COMMENT '扫描问题表';
