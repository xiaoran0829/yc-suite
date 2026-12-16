package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaKbCategory;
import com.huisong.oa.entity.OaKbDoc;
import com.huisong.oa.mapper.OaKbCategoryMapper;
import com.huisong.oa.mapper.OaKbDocMapper;
import com.huisong.oa.service.KbService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 知识库实现。
 *
 * <p>可见范围：PUBLIC 全员可见；DEPT 同部门可见；PRIVATE 仅作者可见。
 * 编辑与删除只有作者本人可做（管理员后续可扩）。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class KbServiceImpl implements KbService {

    private final OaKbCategoryMapper catMapper;
    private final OaKbDocMapper docMapper;

    public KbServiceImpl(OaKbCategoryMapper catMapper, OaKbDocMapper docMapper) {
        this.catMapper = catMapper;
        this.docMapper = docMapper;
    }

    @Override
    public List<OaKbCategory> categories() {
        return catMapper.selectList(new LambdaQueryWrapper<OaKbCategory>()
                .orderByAsc(OaKbCategory::getSort).orderByAsc(OaKbCategory::getId));
    }

    @Override
    public Long saveCategory(OaKbCategory cat) {
        if (!StringUtils.hasText(cat.getCatName())) {
            throw new BizException(400, "分类名称不能为空");
        }
        if (cat.getId() == null) {
            cat.setParentId(cat.getParentId() == null ? 0L : cat.getParentId());
            cat.setTenantId(0L);
            cat.setCreateTime(LocalDateTime.now());
            catMapper.insert(cat);
            return cat.getId();
        }
        catMapper.updateById(cat);
        return cat.getId();
    }

    @Override
    public PageResult<OaKbDoc> page(Long categoryId, String keyword, Long userId, Long deptId,
                                    int pageNum, int pageSize) {
        LambdaQueryWrapper<OaKbDoc> w = new LambdaQueryWrapper<OaKbDoc>()
                .eq(OaKbDoc::getStatus, 1);
        if (categoryId != null) {
            w.eq(OaKbDoc::getCategoryId, categoryId);
        }
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(OaKbDoc::getTitle, keyword)
                    .or().like(OaKbDoc::getSummary, keyword)
                    .or().like(OaKbDoc::getTags, keyword));
        }
        // 可见范围过滤
        w.and(x -> x.eq(OaKbDoc::getScope, "PUBLIC")
                .or(y -> y.eq(OaKbDoc::getScope, "PRIVATE").eq(OaKbDoc::getAuthorId, userId))
                .or(y -> {
                    y.eq(OaKbDoc::getScope, "DEPT");
                    if (deptId != null) {
                        y.eq(OaKbDoc::getDeptId, deptId);
                    } else {
                        y.eq(OaKbDoc::getAuthorId, userId);
                    }
                }));
        w.orderByDesc(OaKbDoc::getUpdateTime).orderByDesc(OaKbDoc::getId);
        Page<OaKbDoc> p = docMapper.selectPage(new Page<>(pageNum, pageSize), w);
        fillNames(p.getRecords());
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    public OaKbDoc detail(Long id) {
        OaKbDoc d = docMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "文档不存在");
        }
        OaKbDoc upd = new OaKbDoc();
        upd.setId(id);
        upd.setViewCount((d.getViewCount() == null ? 0 : d.getViewCount()) + 1);
        docMapper.updateById(upd);
        d.setViewCount((d.getViewCount() == null ? 0 : d.getViewCount()) + 1);
        fillNames(List.of(d));
        return d;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(OaKbDoc doc, Long operatorId) {
        if (!StringUtils.hasText(doc.getTitle())) {
            throw new BizException(400, "标题不能为空");
        }
        if (doc.getCategoryId() == null) {
            throw new BizException(400, "请选择分类");
        }
        if (doc.getId() == null) {
            doc.setAuthorId(operatorId);
            doc.setVersion(1);
            doc.setViewCount(0);
            doc.setStatus(1);
            doc.setScope(StringUtils.hasText(doc.getScope()) ? doc.getScope() : "PUBLIC");
            doc.setTenantId(0L);
            doc.setCreateTime(LocalDateTime.now());
            doc.setUpdateTime(LocalDateTime.now());
            doc.setDelFlag(0);
            docMapper.insert(doc);
            return doc.getId();
        }
        OaKbDoc old = docMapper.selectById(doc.getId());
        if (old == null) {
            throw new BizException(404, "文档不存在");
        }
        if (!operatorId.equals(old.getAuthorId())) {
            throw new BizException(403, "只有作者本人可以修改");
        }
        OaKbDoc upd = new OaKbDoc();
        upd.setId(old.getId());
        upd.setCategoryId(doc.getCategoryId());
        upd.setTitle(doc.getTitle());
        upd.setContent(doc.getContent());
        upd.setSummary(doc.getSummary());
        upd.setTags(doc.getTags());
        upd.setScope(doc.getScope());
        upd.setDeptId(doc.getDeptId());
        upd.setVersion((old.getVersion() == null ? 1 : old.getVersion()) + 1);
        upd.setUpdateTime(LocalDateTime.now());
        docMapper.updateById(upd);
        return old.getId();
    }

    @Override
    public void remove(Long id, Long operatorId) {
        OaKbDoc d = docMapper.selectById(id);
        if (d == null) {
            throw new BizException(404, "文档不存在");
        }
        if (!operatorId.equals(d.getAuthorId())) {
            throw new BizException(403, "只有作者本人可以删除");
        }
        docMapper.deleteById(id);
    }

    private void fillNames(List<OaKbDoc> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Map<Long, String> catMap = categories().stream()
                .collect(Collectors.toMap(OaKbCategory::getId, OaKbCategory::getCatName));
        for (OaKbDoc d : list) {
            d.setCategoryName(catMap.get(d.getCategoryId()));
        }
    }
}
