package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaKbCategory;
import com.huisong.oa.entity.OaKbDoc;

import java.util.List;

/**
 * 知识库服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface KbService {

    /** 分类树（平铺返回，前端组树） */
    List<OaKbCategory> categories();

    Long saveCategory(OaKbCategory cat);

    /** 文档分页，按可见范围过滤 */
    PageResult<OaKbDoc> page(Long categoryId, String keyword, Long userId, Long deptId,
                             int pageNum, int pageSize);

    /** 详情（浏览数 +1） */
    OaKbDoc detail(Long id);

    Long save(OaKbDoc doc, Long operatorId);

    void remove(Long id, Long operatorId);
}
