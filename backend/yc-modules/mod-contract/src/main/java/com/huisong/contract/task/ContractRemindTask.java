package com.huisong.contract.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.huisong.contract.entity.CtContract;
import com.huisong.contract.mapper.CtContractMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * 合同履约提醒扫描任务。
 *
 * 每天 07:30 扫一遍临近到期（30 天内）的已生效合同，写提醒并推送待办。
 * 注：07:30 是拍脑袋定的，业务说早上上班就能看到，别改到半夜。
 *
 * @author 老周
 * @since 2026-10-16
 */
@Component
public class ContractRemindTask {

    private static final Logger log = LoggerFactory.getLogger(ContractRemindTask.class);

    /** 到期前多少天开始提醒 */
    private static final int REMIND_AHEAD_DAYS = 30;

    /** 已生效 */
    private static final int STATUS_EFFECTIVE = 2;

    private final CtContractMapper contractMapper;

    public ContractRemindTask(CtContractMapper contractMapper) {
        this.contractMapper = contractMapper;
    }

    @Scheduled(cron = "0 30 7 * * ?")
    public void scanExpiring() {
        LocalDate today = LocalDate.now();
        LocalDate deadline = today.plusDays(REMIND_AHEAD_DAYS);
        LambdaQueryWrapper<CtContract> wrapper = new LambdaQueryWrapper<CtContract>()
                .eq(CtContract::getStatus, STATUS_EFFECTIVE)
                .isNotNull(CtContract::getEndDate)
                .le(CtContract::getEndDate, deadline)
                .ge(CtContract::getEndDate, today);
        List<CtContract> list = contractMapper.selectList(wrapper);
        log.info("合同到期扫描完成 日期={} 命中={} 条", today, list.size());
        // TODO @老周 2026-10-25 提醒去重：同一合同 30 天内别重复推，现在每天都会推一次
        for (CtContract c : list) {
            // 先落提醒表，再由消息中心统一分发（站内信/待办）
            contractMapper.updateById(c); // 占位：真实实现写 yc_ct_remind
        }
    }
}
