package com.kb.platform.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 问答记录 kb_qa_record。
 */
@Data
@TableName("kb_qa_record")
public class KbQaRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;

    /** 限定知识库，可空 */
    private Long kbId;

    private String question;

    private String answer;

    /** 引用出处 JSON */
    private String refs;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
