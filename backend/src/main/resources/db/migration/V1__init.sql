-- =====================================================================
-- V1: 认证授权基础表（阶段 1）
--   1. kb_user      用户表
--   2. kb_role      角色表（ADMIN / USER 固定两种）
--   3. kb_user_role 用户-角色关联表（两级 RBAC）
--   4. 初始化两个角色 + 一个管理员账号 admin / admin123
-- 约定：已执行过的迁移脚本不得修改，只能新增 V2__xxx.sql
-- =====================================================================

CREATE TABLE IF NOT EXISTS kb_user
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(50)  NOT NULL COMMENT '用户名，唯一',
    password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
    nickname    VARCHAR(50)  NOT NULL COMMENT '昵称',
    email       VARCHAR(100) DEFAULT NULL COMMENT '邮箱，可空',
    status      TINYINT      NOT NULL DEFAULT 1 COMMENT '0=禁用 1=正常',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '0=未删 1=已删',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_username (username)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='用户表';

CREATE TABLE IF NOT EXISTS kb_role
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code   VARCHAR(50) NOT NULL COMMENT '角色编码：ADMIN / USER',
    role_name   VARCHAR(50) NOT NULL COMMENT '角色名称：管理员 / 普通用户',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    deleted     TINYINT     NOT NULL DEFAULT 0 COMMENT '0=未删 1=已删',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='角色表';

CREATE TABLE IF NOT EXISTS kb_user_role
(
    id      BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '用户 id',
    role_id BIGINT NOT NULL COMMENT '角色 id',
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_user_role_role (role_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='用户-角色关联表';

-- ---------- 初始化数据 ----------
INSERT INTO kb_role (role_code, role_name)
VALUES ('ADMIN', '管理员'),
       ('USER', '普通用户');

-- 管理员账号：admin / admin123（BCrypt 加密，登录后请及时改密码）
INSERT INTO kb_user (username, password, nickname, email, status)
VALUES ('admin', '$2b$10$u5ZmzHBU6DiKrmAZkjr6tOUOm.YkoRTKAR7GKuDZ1XhunE0p5WHP.', '超级管理员', NULL, 1);

-- 给 admin 绑定 ADMIN 角色
INSERT INTO kb_user_role (user_id, role_id)
SELECT u.id, r.id
FROM kb_user u
         INNER JOIN kb_role r ON r.role_code = 'ADMIN'
WHERE u.username = 'admin';
