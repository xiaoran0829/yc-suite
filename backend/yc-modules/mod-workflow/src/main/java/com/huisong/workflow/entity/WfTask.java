package com.huisong.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程任务（待办）。
 *
 * @author 老周
 * @since 2026-10-08
 */
@TableName("yc_wf_task")
public class WfTask implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long instanceId;

    private String nodeName;

    /** 节点稳定 key（graph_json v2；v1 线性定义可空） */
    private String nodeKey;

    /** 会签分组：&lt;nodeKey&gt;#&lt;activationSeq&gt;；非会签为空 */
    private String signGroup;

    /** 退回用：推入当前节点的来源节点 key（M1 仅落值，语义属 M3） */
    private String parentNodeKey;

    /** 处理人ID */
    private Long assigneeId;

    /** 处理人类型：role/dept_leader/user */
    private String assigneeType;

    /** 0待办 1已办 5知会未读 6知会已读预留（2/3/4 保留不用；知会不进待办/已办统计） */
    private Integer status;

    /** agree/reject/transfer/cancel/return/add_sign/cc */
    private String action;

    private String opinion;

    private LocalDateTime handleTime;

    /** 超时时间，用于催办 */
    private LocalDateTime dueTime;

    private Long tenantId;

    private LocalDateTime createTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getInstanceId() {
        return instanceId;
    }

    public void setInstanceId(Long instanceId) {
        this.instanceId = instanceId;
    }

    public String getNodeName() {
        return nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getNodeKey() {
        return nodeKey;
    }

    public void setNodeKey(String nodeKey) {
        this.nodeKey = nodeKey;
    }

    public String getSignGroup() {
        return signGroup;
    }

    public void setSignGroup(String signGroup) {
        this.signGroup = signGroup;
    }

    public String getParentNodeKey() {
        return parentNodeKey;
    }

    public void setParentNodeKey(String parentNodeKey) {
        this.parentNodeKey = parentNodeKey;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    public String getAssigneeType() {
        return assigneeType;
    }

    public void setAssigneeType(String assigneeType) {
        this.assigneeType = assigneeType;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getOpinion() {
        return opinion;
    }

    public void setOpinion(String opinion) {
        this.opinion = opinion;
    }

    public LocalDateTime getHandleTime() {
        return handleTime;
    }

    public void setHandleTime(LocalDateTime handleTime) {
        this.handleTime = handleTime;
    }

    public LocalDateTime getDueTime() {
        return dueTime;
    }

    public void setDueTime(LocalDateTime dueTime) {
        this.dueTime = dueTime;
    }

    public Long getTenantId() {
        return tenantId;
    }

    public void setTenantId(Long tenantId) {
        this.tenantId = tenantId;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
