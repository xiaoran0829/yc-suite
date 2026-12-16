package com.huisong.workflow.event;

import org.springframework.context.ApplicationEvent;

/**
 * 流程结束事件。
 *
 * 业务模块监听它做后续动作：合同 → 置为已生效；OA 请假 → 写考勤。
 * 用事件解耦，省得 workflow 反向依赖各业务模块。
 *
 * @author 老周
 * @since 2026-10-08
 */
public class WorkflowFinishedEvent extends ApplicationEvent {

    private static final long serialVersionUID = 1L;

    private final Long instanceId;

    private final String bizType;

    private final Long bizId;

    /** 是否审批通过 */
    private final boolean pass;

    public WorkflowFinishedEvent(Object source, Long instanceId, String bizType, Long bizId, boolean pass) {
        super(source);
        this.instanceId = instanceId;
        this.bizType = bizType;
        this.bizId = bizId;
        this.pass = pass;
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

    public boolean isPass() {
        return pass;
    }
}
