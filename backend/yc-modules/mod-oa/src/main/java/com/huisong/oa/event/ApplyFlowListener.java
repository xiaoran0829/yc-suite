package com.huisong.oa.event;

import com.huisong.workflow.event.WorkflowFinishedEvent;
import com.huisong.oa.service.ApplyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 监听审批流结束，回写申请单状态。
 *
 * 用事件而不是让 workflow 直接调 OA：workflow 不认识 oa_apply 这个业务，
 * 各业务模块各自认领自己的 bizType。后续财务报销生成凭证也从这里挂。
 *
 * @author 小林
 * @since 2026-10-22
 */
@Component
public class ApplyFlowListener {

    private static final Logger log = LoggerFactory.getLogger(ApplyFlowListener.class);

    /** 申请单在流程里的业务类型，和 ApplyServiceImpl 提交时塞的一致 */
    private static final String BIZ_TYPE = "oa_apply";

    private final ApplyService applyService;

    public ApplyFlowListener(ApplyService applyService) {
        this.applyService = applyService;
    }

    @EventListener
    public void onWorkflowFinished(WorkflowFinishedEvent event) {
        if (!BIZ_TYPE.equals(event.getBizType())) {
            return;
        }
        log.info("收到流程结束事件 instanceId={} bizId={} 结果={}",
                event.getInstanceId(), event.getBizId(), event.isPass() ? "通过" : "驳回");
        applyService.handleFlowResult(event.getBizId(), event.isPass());
    }
}
