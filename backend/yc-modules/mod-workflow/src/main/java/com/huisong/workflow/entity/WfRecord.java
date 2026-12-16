package com.huisong.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 审批流转记录（只插不改）。
 *
 * 详情页的「审批历史」时间线读的就是这张表，按 record_time 正序排。
 *
 * @author 老周
 * @since 2026-10-21
 */
@TableName("yc_wf_record")
public class WfRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long instanceId;

    /** 发起/撤销这类实例级动作没有 task，留空 */
    private Long taskId;

    private String nodeName;

    /**
     * 图节点 key（列 yc_wf_record.node_key，M1 迁移 V20261015180000 已建）。
     *
     * <p>时间线按节点归类、退回计数（COALESCE(record.node_key, task.node_key)）都靠它；
     * 发起/撤销这类实例级动作没有节点，传 {@code "start"} 或不传。</p>
     */
    private String nodeKey;

    private Long operatorId;

    /** submit/agree/reject/transfer/revoke/cancel */
    private String action;

    private String opinion;

    private LocalDateTime recordTime;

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

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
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

    public Long getOperatorId() {
        return operatorId;
    }

    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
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

    public LocalDateTime getRecordTime() {
        return recordTime;
    }

    public void setRecordTime(LocalDateTime recordTime) {
        this.recordTime = recordTime;
    }
}
