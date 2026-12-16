package com.huisong.workflow.dto;

import com.huisong.workflow.service.TaskActionPolicy;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * {@code GET /wf/tasks/{id}/actions} 返回体（审批台用；卡 §14.4 / §16 #4 / FE BE-M3-03）。
 *
 * <p>字段与前端清单同形：{@code taskKind} + 5 个 {@code can*} + {@code returnTargets} +
 * {@code countersignProgress}；另加 {@code denyCode}（卡 §14.6 八值）与 {@code denyReason}（tooltip）。</p>
 *
 * <p>{@code actions} 为动作码数组 —— 令单 L7 要求孤儿实例返回 {@code actions=[]}；
 * 该字段是 FE 清单 BE-M3-03 之外<b>追加</b>的（只用不改），前端不消费也不影响。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
public class TaskActionsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** approve / countersign / addsign / cc（卡 §14.5 四值）。 */
    private String taskKind;

    private Boolean canApprove = Boolean.FALSE;

    private Boolean canReject = Boolean.FALSE;

    private Boolean canTransfer = Boolean.FALSE;

    private Boolean canReturn = Boolean.FALSE;

    private Boolean canAddSign = Boolean.FALSE;

    /** 退回候选（卡 §14.3：M3 只产 kind=prev）。 */
    private List<TaskActionPolicy.ReturnTarget> returnTargets = Collections.emptyList();

    /** 会签进度；U2 #1 未落会签聚合，孤儿场景恒 null。 */
    private CountersignProgress countersignProgress;

    /** 允许的动作码（孤儿实例为空数组，不返回 null）。 */
    private List<String> actions = Collections.emptyList();

    /** 机器码，八值见 {@link TaskActionPolicy#DENY_CODES}。 */
    private String denyCode = TaskActionPolicy.DENY_NONE;

    /** 中文提示（可空）。 */
    private String denyReason;

    public String getTaskKind() {
        return taskKind;
    }

    public void setTaskKind(String taskKind) {
        this.taskKind = taskKind;
    }

    public Boolean getCanApprove() {
        return canApprove;
    }

    public void setCanApprove(Boolean canApprove) {
        this.canApprove = canApprove;
    }

    public Boolean getCanReject() {
        return canReject;
    }

    public void setCanReject(Boolean canReject) {
        this.canReject = canReject;
    }

    public Boolean getCanTransfer() {
        return canTransfer;
    }

    public void setCanTransfer(Boolean canTransfer) {
        this.canTransfer = canTransfer;
    }

    public Boolean getCanReturn() {
        return canReturn;
    }

    public void setCanReturn(Boolean canReturn) {
        this.canReturn = canReturn;
    }

    public Boolean getCanAddSign() {
        return canAddSign;
    }

    public void setCanAddSign(Boolean canAddSign) {
        this.canAddSign = canAddSign;
    }

    public List<TaskActionPolicy.ReturnTarget> getReturnTargets() {
        return returnTargets;
    }

    public void setReturnTargets(List<TaskActionPolicy.ReturnTarget> returnTargets) {
        this.returnTargets = returnTargets == null ? Collections.emptyList() : returnTargets;
    }

    public CountersignProgress getCountersignProgress() {
        return countersignProgress;
    }

    public void setCountersignProgress(CountersignProgress countersignProgress) {
        this.countersignProgress = countersignProgress;
    }

    public List<String> getActions() {
        return actions;
    }

    public void setActions(List<String> actions) {
        this.actions = actions == null ? Collections.emptyList() : actions;
    }

    public String getDenyCode() {
        return denyCode;
    }

    public void setDenyCode(String denyCode) {
        this.denyCode = denyCode;
    }

    public String getDenyReason() {
        return denyReason;
    }

    public void setDenyReason(String denyReason) {
        this.denyReason = denyReason;
    }

    /** 会签进度 {@code {done,total}}。 */
    public static class CountersignProgress implements Serializable {

        private static final long serialVersionUID = 1L;

        private Integer done;

        private Integer total;

        public CountersignProgress() {
        }

        public CountersignProgress(Integer done, Integer total) {
            this.done = done;
            this.total = total;
        }

        public Integer getDone() {
            return done;
        }

        public void setDone(Integer done) {
            this.done = done;
        }

        public Integer getTotal() {
            return total;
        }

        public void setTotal(Integer total) {
            this.total = total;
        }
    }
}
