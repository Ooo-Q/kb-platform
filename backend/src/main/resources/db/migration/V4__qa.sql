-- =====================================================================
-- V4: 问答记录表（阶段 5）
-- 一次提问 + 一次完整回答 + 引用出处 JSON
-- =====================================================================

CREATE TABLE IF NOT EXISTS kb_qa_record
(
    id          BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id     BIGINT   NOT NULL COMMENT '提问用户',
    kb_id       BIGINT   DEFAULT NULL COMMENT '限定知识库，可空（全局问答）',
    question    TEXT     NOT NULL COMMENT '问题',
    answer      TEXT COMMENT '回答（流式结束后写入）',
    refs        TEXT COMMENT '引用出处 JSON',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_qa_user (user_id),
    KEY idx_qa_kb (kb_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='问答记录';
