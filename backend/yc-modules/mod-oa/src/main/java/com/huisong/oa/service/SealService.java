package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.dto.SealQuery;
import com.huisong.oa.dto.SealSignCmd;
import com.huisong.oa.dto.SealVerifyResult;
import com.huisong.oa.entity.OaSeal;

/**
 * 电子签章业务接口（演示级）。
 *
 * 闭环：发起签章 → 签署（写入 sha256 摘要）→ 按 sha256 验签 → 查询。
 *
 * @author 小林
 * @since 2026-10-07
 */
public interface SealService {

    /** 发起签章，落一条待签署记录，返回主键。 */
    Long initiate(OaSeal seal);

    /** 签署：写入签署方、签章 sha256 摘要与签署时间戳，状态转「已签署」。 */
    void sign(Long id, SealSignCmd cmd);

    /** 详情，不存在（或已逻辑删除）抛 404。 */
    OaSeal getDetail(Long id);

    /** 分页查询。 */
    PageResult<OaSeal> page(SealQuery query);

    /** 验签：比对库内摘要与传入摘要，返回是否一致。 */
    SealVerifyResult verify(Long id, String provided);
}
