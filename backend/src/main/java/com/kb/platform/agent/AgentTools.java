package com.kb.platform.agent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kb.platform.entity.KbCategory;
import com.kb.platform.entity.KbDocument;
import com.kb.platform.entity.KbKnowledgeBase;
import com.kb.platform.mapper.KbCategoryMapper;
import com.kb.platform.mapper.KbDocumentMapper;
import com.kb.platform.mapper.KbKnowledgeBaseMapper;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Agent 可调用的三个工具（Function Calling）。
 * <p>工具执行线程没有 SecurityContext，所以用户身份在构造时传入。</p>
 */
@Slf4j
@RequiredArgsConstructor
public class AgentTools {

    private static final int EXCERPT_LENGTH = 800;
    private static final int MAX_SUMMARY_CHARS = 6000;

    private final KbDocumentMapper docMapper;
    private final KbCategoryMapper categoryMapper;
    private final KbKnowledgeBaseMapper kbMapper;
    private final Long userId;
    private final boolean admin;

    @Tool("汇总某个分类下所有文档的主要内容。参数 categoryId 是分类 id（整数）。")
    public String summarizeCategory(Long categoryId) {
        if (categoryId == null) {
            return "缺少 categoryId";
        }
        KbCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            return "分类不存在：categoryId=" + categoryId;
        }
        KbKnowledgeBase kb = kbMapper.selectById(category.getKbId());
        if (!canView(kb)) {
            return "没有该分类的访问权限";
        }

        List<KbCategory> all = categoryMapper.selectList(Wrappers.<KbCategory>lambdaQuery()
                .eq(KbCategory::getKbId, category.getKbId()));
        List<Long> categoryIds = new ArrayList<>();
        collectChildren(all, categoryId, categoryIds);
        categoryIds.add(categoryId);

        List<KbDocument> docs = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                .eq(KbDocument::getKbId, category.getKbId())
                .in(KbDocument::getCategoryId, categoryIds));
        if (docs.isEmpty()) {
            return "分类「" + category.getName() + "」下暂无文档";
        }

        StringBuilder builder = new StringBuilder();
        builder.append("分类「").append(category.getName()).append("」共 ").append(docs.size()).append(" 篇文档：\n");
        for (KbDocument doc : docs) {
            String excerpt = excerpt(doc.getContent(), EXCERPT_LENGTH);
            String block = "【" + doc.getId() + "】《" + doc.getTitle() + "》\n"
                    + (excerpt.isEmpty() ? "（尚未解析出内容）" : excerpt) + "\n\n";
            if (builder.length() + block.length() > MAX_SUMMARY_CHARS) {
                builder.append("（内容过多，已截断）");
                break;
            }
            builder.append(block);
        }
        log.info("Agent 工具 summarizeCategory: categoryId={}, 文档数={}", categoryId, docs.size());
        return builder.toString();
    }

    @Tool("对比两篇文档。参数 docId1、docId2 是两篇文档的 id（整数）。")
    public String compareDocs(Long docId1, Long docId2) {
        KbDocument first = docId1 == null ? null : docMapper.selectById(docId1);
        KbDocument second = docId2 == null ? null : docMapper.selectById(docId2);
        if (first == null || second == null) {
            return "文档不存在，请确认 docId";
        }
        if (!canView(kbMapper.selectById(first.getKbId())) || !canView(kbMapper.selectById(second.getKbId()))) {
            return "没有文档访问权限";
        }
        log.info("Agent 工具 compareDocs: {} vs {}", docId1, docId2);
        return "文档A【" + first.getId() + "】《" + first.getTitle() + "》\n"
                + excerpt(first.getContent(), 1500)
                + "\n\n文档B【" + second.getId() + "】《" + second.getTitle() + "》\n"
                + excerpt(second.getContent(), 1500);
    }

    @Tool("列出最近更新的文档，limit 为返回条数（默认 10，最大 50）。返回内容含文档 id、标题、所属知识库、更新时间。")
    public String listRecentDocs(Integer limit) {
        int size = limit == null ? 10 : Math.max(1, Math.min(limit, 50));
        List<KbDocument> docs = docMapper.selectList(Wrappers.<KbDocument>lambdaQuery()
                .orderByDesc(KbDocument::getCreateTime)
                .last("LIMIT " + size));
        List<KbDocument> visible = docs.stream()
                .filter(doc -> canView(kbMapper.selectById(doc.getKbId())))
                .toList();
        if (visible.isEmpty()) {
            return "暂无可查看的文档";
        }
        StringBuilder builder = new StringBuilder("最近更新的文档：\n");
        for (KbDocument doc : visible) {
            KbKnowledgeBase kb = kbMapper.selectById(doc.getKbId());
            builder.append("- id=").append(doc.getId())
                    .append(" 《").append(doc.getTitle()).append("》")
                    .append("（知识库：").append(kb == null ? "未知" : kb.getName()).append("，")
                    .append(doc.getCreateTime()).append("）\n");
        }
        log.info("Agent 工具 listRecentDocs: 条数={}", visible.size());
        return builder.toString();
    }

    private boolean canView(KbKnowledgeBase kb) {
        if (admin) {
            return true;
        }
        return kb != null && (Objects.equals(kb.getIsPublic(), 1) || Objects.equals(kb.getOwnerId(), userId));
    }

    private void collectChildren(List<KbCategory> all, Long parentId, List<Long> result) {
        for (KbCategory category : all) {
            if (Objects.equals(parentId, category.getParentId())) {
                result.add(category.getId());
                collectChildren(all, category.getId(), result);
            }
        }
    }

    private String excerpt(String content, int max) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= max ? normalized : normalized.substring(0, max) + "…";
    }
}
