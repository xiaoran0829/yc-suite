package com.huisong.fin.service;

import com.huisong.fin.entity.FinAccount;

import java.util.List;

/**
 * 会计科目服务。
 *
 * @author 技术线
 * @since 2026-12-11
 */
public interface FinAccountService {

    /** 科目树（按编码排序的平铺列表，前端自行组树） */
    List<FinAccount> tree(String category);

    /** 末级科目（可记账的） */
    List<FinAccount> detailAccounts(String category);

    Long create(FinAccount account);

    void update(FinAccount account);

    void remove(Long id);
}
