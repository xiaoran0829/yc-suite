package com.huisong.contract.event;

import com.huisong.contract.service.ContractService;
import com.huisong.workflow.event.WorkflowFinishedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 合同审批结果监听。
 *
 * 流程模块不认识合同，走事件往外抛；合同这边按 bizType 认领自己的单子。
 * 加新业务只需再写一个同款监听器，流程模块不用动。
 *
 * @author 阿May
 * @since 2026-10-25
 */
@Component
public class ContractFlowListener {

    private static final Logger log = LoggerFactory.getLogger(ContractFlowListener.class);

    /** 必须和 ContractServiceImpl.submit 里写的 bizType 一致 */
    private static final String BIZ_TYPE = "contract";

    private final ContractService contractService;

    public ContractFlowListener(ContractService contractService) {
        this.contractService = contractService;
    }

    @EventListener
    public void onWorkflowFinished(WorkflowFinishedEvent event) {
        if (!BIZ_TYPE.equals(event.getBizType())) {
            return;
        }
        log.info("收到合同审批结果 instanceId={} bizId={} pass={}",
                event.getInstanceId(), event.getBizId(), event.isPass());
        contractService.handleFlowResult(event.getBizId(), event.isPass());
    }
}
