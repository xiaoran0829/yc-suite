package com.huisong.erp.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.erp.entity.ErpPayment;
import com.huisong.erp.mapper.ErpPaymentMapper;
import com.huisong.erp.service.ErpPaymentService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 收付款登记实现。
 *
 * <p>只记账，不做自动核销（哪笔收款冲哪张单）。核销需要业务规则
 * （先冲老账还是指定单据），V1.3 再说。现在按往来单位看总额已经够用。</p>
 *
 * @author 技术线
 * @since 2026-12-11
 */
@Service
public class ErpPaymentServiceImpl implements ErpPaymentService {

    private static final String TYPE_RECEIVE = "RECEIVE";
    private static final String TYPE_PAY = "PAY";

    private final ErpPaymentMapper paymentMapper;

    public ErpPaymentServiceImpl(ErpPaymentMapper paymentMapper) {
        this.paymentMapper = paymentMapper;
    }

    @Override
    public PageResult<ErpPayment> page(String payType, Long partyId, LocalDate from, LocalDate to,
                                       int pageNum, int pageSize) {
        LambdaQueryWrapper<ErpPayment> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(payType)) {
            w.eq(ErpPayment::getPayType, payType);
        }
        if (partyId != null) {
            w.eq(ErpPayment::getPartyId, partyId);
        }
        if (from != null) {
            w.ge(ErpPayment::getPayDate, from);
        }
        if (to != null) {
            w.le(ErpPayment::getPayDate, to);
        }
        w.orderByDesc(ErpPayment::getPayDate).orderByDesc(ErpPayment::getId);
        Page<ErpPayment> page = paymentMapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(page.getTotal(), pageNum, pageSize, page.getRecords());
    }

    @Override
    public Long create(ErpPayment payment, Long operatorId) {
        if (payment.getPartyId() == null) {
            throw new BizException(400, "请选择往来单位");
        }
        if (payment.getAmount() == null || payment.getAmount().signum() <= 0) {
            throw new BizException(400, "金额必须大于 0");
        }
        String type = StringUtils.hasText(payment.getPayType()) ? payment.getPayType().toUpperCase() : TYPE_RECEIVE;
        if (!TYPE_RECEIVE.equals(type) && !TYPE_PAY.equals(type)) {
            throw new BizException(400, "类型只能是 RECEIVE 或 PAY");
        }
        payment.setPayType(type);
        payment.setPayNo(nextPayNo(type));
        if (payment.getPayDate() == null) {
            payment.setPayDate(LocalDate.now());
        }
        payment.setCreateBy(operatorId);
        payment.setCreateTime(LocalDateTime.now());
        payment.setDelFlag(0);
        paymentMapper.insert(payment);
        return payment.getId();
    }

    @Override
    public void remove(Long id) {
        if (paymentMapper.selectById(id) == null) {
            throw new BizException(404, "记录不存在");
        }
        paymentMapper.deleteById(id);
    }

    @Override
    public Map<Long, BigDecimal> sumByParty(String payType, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<ErpPayment> w = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(payType)) {
            w.eq(ErpPayment::getPayType, payType);
        }
        if (from != null) {
            w.ge(ErpPayment::getPayDate, from);
        }
        if (to != null) {
            w.le(ErpPayment::getPayDate, to);
        }
        List<ErpPayment> list = paymentMapper.selectList(w);
        Map<Long, BigDecimal> map = new LinkedHashMap<>();
        for (ErpPayment p : list) {
            map.merge(p.getPartyId(), p.getAmount() == null ? BigDecimal.ZERO : p.getAmount(),
                    BigDecimal::add);
        }
        return map;
    }

    private String nextPayNo(String type) {
        String prefix = (TYPE_RECEIVE.equals(type) ? "RC" : "PY")
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long count = paymentMapper.selectCount(new LambdaQueryWrapper<ErpPayment>()
                .likeRight(ErpPayment::getPayNo, prefix));
        return prefix + String.format("%03d", (count == null ? 0 : count) + 1);
    }
}
