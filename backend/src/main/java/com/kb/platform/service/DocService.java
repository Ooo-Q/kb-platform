package com.kb.platform.service;

import com.kb.platform.dto.DocUpdateRequest;
import com.kb.platform.dto.DocVO;
import com.kb.platform.dto.PageResult;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 文档服务：上传（对象存储）、列表、详情、编辑、删除、关键词搜索。
 */
public interface DocService {

    DocVO upload(MultipartFile file, Long kbId, Long categoryId, String tags, String title);

    PageResult<DocVO> page(long pageNum, long pageSize, Long kbId, Long categoryId, Integer status, String keyword, Boolean mine);

    DocVO detail(Long id);

    DocVO update(Long id, DocUpdateRequest request);

    void delete(Long id);

    List<DocVO> search(String keyword);
}
