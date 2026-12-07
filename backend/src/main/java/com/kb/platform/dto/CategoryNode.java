package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 分类树节点。
 */
@Data
@Schema(description = "分类树节点")
public class CategoryNode implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String name;

    private Long parentId;

    private Integer sort;

    @Schema(description = "子分类")
    private List<CategoryNode> children = new ArrayList<>();
}
