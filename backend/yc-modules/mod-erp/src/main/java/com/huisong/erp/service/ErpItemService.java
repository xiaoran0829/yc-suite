package com.huisong.erp.service;

import com.huisong.common.core.PageResult;
import com.huisong.erp.dto.ErpItemQuery;
import com.huisong.erp.entity.ErpMaterial;

/**
 * 物料（基础资料）业务接口。
 *
 * @author 阿强
 * @since 2026-10-07
 */
public interface ErpItemService {

    /** 只读分页列表。 */
    PageResult<ErpMaterial> page(ErpItemQuery query);

    /** 新增物料（编码唯一校验由本方法负责）。 */
    Long create(ErpMaterial material);

    /** 编辑物料（编码改动同样校验唯一）。 */
    void update(Long id, ErpMaterial material);

    /** 删除（逻辑删除）。 */
    void remove(Long id);
}
