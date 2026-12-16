package com.huisong.fin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.common.exception.BizException;
import com.huisong.fin.entity.FinAccount;
import com.huisong.fin.mapper.FinAccountMapper;
import com.huisong.fin.service.FinAccountService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会计科目实现。
 *
 * <p>科目编码规则：一级 4 位（1002），二级 6 位（100201）。新增时按上级编码 + 两位序号生成。</p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
@Service
public class FinAccountServiceImpl implements FinAccountService {

    private final FinAccountMapper accountMapper;

    public FinAccountServiceImpl(FinAccountMapper accountMapper) {
        this.accountMapper = accountMapper;
    }

    @Override
    public List<FinAccount> tree(String category) {
        LambdaQueryWrapper<FinAccount> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(category)) {
            w.eq(FinAccount::getCategory, category);
        }
        w.eq(FinAccount::getStatus, 1).orderByAsc(FinAccount::getAccountCode);
        return accountMapper.selectList(w);
    }

    @Override
    public List<FinAccount> detailAccounts(String category) {
        LambdaQueryWrapper<FinAccount> w = new LambdaQueryWrapper<FinAccount>()
                .eq(FinAccount::getStatus, 1)
                .eq(FinAccount::getIsDetail, 1);
        if (StringUtils.hasText(category)) {
            w.eq(FinAccount::getCategory, category);
        }
        w.orderByAsc(FinAccount::getAccountCode);
        return accountMapper.selectList(w);
    }

    @Override
    public Long create(FinAccount account) {
        if (!StringUtils.hasText(account.getAccountName())) {
            throw new BizException(400, "科目名称不能为空");
        }
        String code = StringUtils.hasText(account.getAccountCode())
                ? account.getAccountCode().trim() : nextCode(account.getParentCode());
        if (!code.matches("\\d{4}|\\d{6}")) {
            throw new BizException(400, "科目编码必须是 4 位或 6 位数字");
        }
        Long dup = accountMapper.selectCount(new LambdaQueryWrapper<FinAccount>()
                .eq(FinAccount::getAccountCode, code));
        if (dup != null && dup > 0) {
            throw new BizException(409, "科目编码已存在：" + code);
        }
        account.setAccountCode(code);
        account.setLevel(code.length() == 4 ? 1 : 2);
        if (!StringUtils.hasText(account.getCategory())) {
            // 一级科目继承首字母类别：1 资产 2 负债 3 权益 4 成本 5 损益
            account.setCategory(categoryOf(code));
        }
        if (!StringUtils.hasText(account.getDirection())) {
            account.setDirection("DEBIT");
        }
        if (account.getIsDetail() == null) {
            account.setIsDetail(1);
        }
        account.setStatus(1);
        account.setTenantId(0L);
        account.setCreateTime(LocalDateTime.now());
        accountMapper.insert(account);

        // 有下级的上级科目取消"末级"标记
        if (StringUtils.hasText(account.getParentCode())) {
            FinAccount parent = accountMapper.selectOne(new LambdaQueryWrapper<FinAccount>()
                    .eq(FinAccount::getAccountCode, account.getParentCode()));
            if (parent != null && Integer.valueOf(1).equals(parent.getIsDetail())) {
                FinAccount upd = new FinAccount();
                upd.setId(parent.getId());
                upd.setIsDetail(0);
                accountMapper.updateById(upd);
            }
        }
        return account.getId();
    }

    @Override
    public void update(FinAccount account) {
        FinAccount old = accountMapper.selectById(account.getId());
        if (old == null) {
            throw new BizException(404, "科目不存在");
        }
        FinAccount upd = new FinAccount();
        upd.setId(account.getId());
        upd.setAccountName(account.getAccountName());
        upd.setAuxTypes(account.getAuxTypes());
        upd.setIsCash(account.getIsCash());
        upd.setIsBank(account.getIsBank());
        upd.setDirection(account.getDirection());
        accountMapper.updateById(upd);
    }

    @Override
    public void remove(Long id) {
        FinAccount acc = accountMapper.selectById(id);
        if (acc == null) {
            throw new BizException(404, "科目不存在");
        }
        Long children = accountMapper.selectCount(new LambdaQueryWrapper<FinAccount>()
                .eq(FinAccount::getParentCode, acc.getAccountCode()));
        if (children != null && children > 0) {
            throw new BizException(409, "该科目有下级科目，不能删除");
        }
        accountMapper.deleteById(id);
    }

    private String nextCode(String parentCode) {
        if (!StringUtils.hasText(parentCode)) {
            throw new BizException(400, "新增一级科目必须指定编码");
        }
        List<FinAccount> children = accountMapper.selectList(new LambdaQueryWrapper<FinAccount>()
                .eq(FinAccount::getParentCode, parentCode)
                .orderByDesc(FinAccount::getAccountCode)
                .last("LIMIT 1"));
        int seq = 1;
        if (!children.isEmpty()) {
            String last = children.get(0).getAccountCode();
            seq = Integer.parseInt(last.substring(last.length() - 2)) + 1;
        }
        return parentCode + String.format("%02d", seq);
    }

    private String categoryOf(String code) {
        switch (code.charAt(0)) {
            case '1': return "ASSET";
            case '2': return "LIABILITY";
            case '3': return "EQUITY";
            case '4': return "COST";
            default: return "PROFIT";
        }
    }
}
