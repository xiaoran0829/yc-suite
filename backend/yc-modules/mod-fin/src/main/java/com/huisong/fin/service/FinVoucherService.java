package com.huisong.fin.service;

import com.huisong.common.core.PageResult;
import com.huisong.fin.entity.FinVoucher;
import com.huisong.fin.entity.FinVoucherItem;

import java.time.LocalDate;
import java.util.List;

/**
 * 凭证服务。
 *
 * <p>状态机：草稿(0) → 已审核(1) → 已记账(2)；红冲生成新的已记账凭证。</p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
public interface FinVoucherService {

    PageResult<FinVoucher> page(String period, Integer status, String bizType, int pageNum, int pageSize);

    /** 凭证详情（含分录） */
    FinVoucher detail(Long id);

    List<FinVoucherItem> items(Long voucherId);

    /** 手工新增/修改凭证（草稿） */
    Long save(FinVoucher voucher, Long operatorId);

    /** 审核（草稿 → 已审核） */
    void audit(Long id, Long operatorId);

    /** 记账（已审核 → 已记账），同时校验期间未结账 */
    void post(Long id, Long operatorId);

    /** 红冲：生成一张借贷相反的已记账凭证 */
    Long reverse(Long id, Long operatorId);

    /** 删除草稿（已审核/已记账不可删） */
    void remove(Long id);

    /**
     * 自动生成凭证（供业务模块调用）。
     *
     * @param bizType 业务类型
     * @param bizId   来源单据 id
     * @param bizNo   来源单号
     * @param summary 摘要
     * @param items   分录（借贷须平衡）
     * @return 凭证 id
     */
    Long autoGenerate(String bizType, Long bizId, String bizNo, String summary,
                      List<FinVoucherItem> items, Long operatorId);

    /** 期间是否已结账 */
    boolean periodClosed(String period);

    /** 期间列表 */
    List<java.util.Map<String, Object>> periods();

    /**
     * 期间结账（硬闸：本期未记账凭证为 0 且上一期间已结账）。
     *
     * @throws com.huisong.common.exception.BizException 409 违反前置条件
     */
    void closePeriod(String period, Long operatorId);

    /** 期间反结账（下一期间已结账时拒绝） */
    void reopenPeriod(String period, Long operatorId);
}
