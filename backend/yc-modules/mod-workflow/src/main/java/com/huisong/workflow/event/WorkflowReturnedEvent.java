package com.huisong.workflow.event;

import org.springframework.context.ApplicationEvent;

/**
 * 流程退回事件（M3 U3）。
 *
 * <p>退回不结束实例：实例仍为审批中，只把当前任务置为已办并在父节点重开待办。
 * 业务模块监听本事件更新单据状态；<b>不得</b>复用 {@link WorkflowFinishedEvent}，
 * 否则会把「退回」误当成「流程结束」。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
public class WorkflowReturnedEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;

    private final Long instanceId;
    private final String bizType;
    private final Long bizId;
    /** 来源节点（被退回的节点）。 */
    private final String fromNode;
    /** 目标节点（父节点）。 */
    private final String toNode;
    private final Long operatorId;

    public WorkflowReturnedEvent(Object source, Long instanceId, String bizType, Long bizId,
                                 String fromNode, String toNode, Long operatorId) {
        super(source);
        this.instanceId = instanceId;
        this.bizType = bizType;
        this.bizId = bizId;
        this.fromNode = fromNode;
        this.toNode = toNode;
        this.operatorId = operatorId;
    }

    public Long getInstanceId() {
        return instanceId;
    }

    public String getBizType() {
        return bizType;
    }

    public Long getBizId() {
        return bizId;
    }

    public String getFromNode() {
        return fromNode;
    }

    public String getToNode() {
        return toNode;
    }

    public Long getOperatorId() {
        return operatorId;
    }
}
