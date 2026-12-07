package com.kb.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.kb.platform.dto.KbDocCount;
import com.kb.platform.entity.KbDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 文档 Mapper。
 */
@Mapper
public interface KbDocumentMapper extends BaseMapper<KbDocument> {

    /**
     * 批量统计知识库下的文档数（知识库列表用，避免 N+1）。
     */
    @Select("<script>"
            + "SELECT kb_id AS kbId, COUNT(*) AS cnt FROM kb_document "
            + "WHERE deleted = 0 AND kb_id IN "
            + "<foreach collection='kbIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " GROUP BY kb_id"
            + "</script>")
    List<KbDocCount> countByKbIds(@Param("kbIds") List<Long> kbIds);
}
