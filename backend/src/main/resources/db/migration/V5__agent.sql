-- =====================================================================
-- V5: 智能助手对话记录表（阶段 6 补）
-- 一次提问 + 一次完整回答 + 工具调用 JSON
-- =====================================================================

CREATE TABLE IF NOT EXISTS kb_agent_record
(
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT   NOT NULL COMMENT '提问用户',
    question    TEXT     NOT NULL COMMENT '问题',
    answer      TEXT     COMMENT '回答（流式结束后写入）',
    tools       TEXT     COMMENT '工具调用 JSON（name + result）',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_agent_user (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='智能助手对话记录';
