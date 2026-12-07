-- =====================================================================
-- V3: 文档切片表（阶段 4）
-- 每篇文档解析后按 500 字 / 重叠 50 字切片，写入本表，向量写 Milvus
-- =====================================================================

CREATE TABLE IF NOT EXISTS kb_chunk
(
    id          BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键（同时作为 Milvus 向量 id）',
    doc_id      BIGINT      NOT NULL COMMENT '所属文档',
    chunk_index INT         NOT NULL COMMENT '切片序号，从 0 开始',
    content     TEXT        NOT NULL COMMENT '切片文本',
    vector_id   VARCHAR(100) DEFAULT NULL COMMENT 'Milvus 向量 id',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_chunk_doc (doc_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='文档切片';
