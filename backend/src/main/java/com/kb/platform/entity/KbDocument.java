package com.kb.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 文档 kb_document。
 */
@Data
@TableName("kb_document")
public class KbDocument implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long kbId;

    private Long categoryId;

    private String title;

    /** 原始文件名 */
    private String fileName;

    /** 对象存储 key（bucket 内路径） */
    private String filePath;

    private Long fileSize;

    /** pdf / doc / docx / md */
    private String fileType;

    /** 0=处理中 1=已完成 2=失败 */
    private Integer status;

    /** 切片数（阶段 4 写入） */
    private Integer chunkCount;

    /** 解析出的纯文本（阶段 4 写入） */
    private String content;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
