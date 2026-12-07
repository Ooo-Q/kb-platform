-- =====================================================================
-- V2: 知识库业务表（阶段 3）
--   kb_knowledge_base 知识库 / kb_category 分类（树形）
--   kb_tag 标签 / kb_doc_tag 文档-标签 / kb_document 文档
-- 约定：已执行过的迁移脚本不得修改，只能新增 V3__xxx.sql
-- =====================================================================

CREATE TABLE IF NOT EXISTS kb_knowledge_base
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    name        VARCHAR(100) NOT NULL COMMENT '知识库名称',
    description VARCHAR(500)  DEFAULT NULL COMMENT '描述',
    owner_id    BIGINT       NOT NULL COMMENT '归属用户',
    is_public   TINYINT      NOT NULL DEFAULT 1 COMMENT '0=私有 1=公开',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_kb_owner (owner_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='知识库';

CREATE TABLE IF NOT EXISTS kb_category
(
    id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    kb_id       BIGINT       NOT NULL COMMENT '所属知识库',
    name        VARCHAR(100) NOT NULL COMMENT '分类名称',
    parent_id   BIGINT       NOT NULL DEFAULT 0 COMMENT '父分类，0=顶级',
    sort        INT          NOT NULL DEFAULT 0 COMMENT '排序，越小越前',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_cat_kb (kb_id),
    KEY idx_cat_parent (parent_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='分类（树形）';

CREATE TABLE IF NOT EXISTS kb_tag
(
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50) NOT NULL COMMENT '标签名，唯一',
    create_time DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted     TINYINT     NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_tag_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='标签';

CREATE TABLE IF NOT EXISTS kb_doc_tag
(
    id     BIGINT NOT NULL AUTO_INCREMENT,
    doc_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_doc_tag (doc_id, tag_id),
    KEY idx_doc_tag_tag (tag_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='文档-标签';

CREATE TABLE IF NOT EXISTS kb_document
(
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    kb_id       BIGINT       NOT NULL COMMENT '所属知识库',
    category_id BIGINT       DEFAULT NULL COMMENT '所属分类，可空',
    title       VARCHAR(200) NOT NULL COMMENT '标题',
    file_name   VARCHAR(200) NOT NULL COMMENT '原始文件名',
    file_path   VARCHAR(500) NOT NULL COMMENT '对象存储 key',
    file_size   BIGINT       NOT NULL DEFAULT 0 COMMENT '字节',
    file_type   VARCHAR(20)  NOT NULL COMMENT 'pdf/doc/docx/md',
    status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0=处理中 1=已完成 2=失败',
    chunk_count INT          NOT NULL DEFAULT 0 COMMENT '切片数（阶段 4 写入）',
    content     LONGTEXT COMMENT '解析出的纯文本（阶段 4 写入，用于预览与关键词搜索）',
    create_by   BIGINT       NOT NULL COMMENT '上传人',
    create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted     TINYINT      NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_doc_kb (kb_id),
    KEY idx_doc_category (category_id),
    KEY idx_doc_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='文档';
