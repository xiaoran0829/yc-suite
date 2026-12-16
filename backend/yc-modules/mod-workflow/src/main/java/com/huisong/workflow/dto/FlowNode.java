package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 流程节点（node_json 反序列化用）。
 *
 * 字段名必须和 node_json 里的 key 一模一样，改一个字母老定义的 json 就废了。
 *
 * @author 老周
 * @since 2026-10-21
 */
public class FlowNode implements Serializable {

    private static final long serialVersionUID = 1L;

    private String nodeName;

    /** user/role/dept_leader */
    private String assigneeType;

    /** user 类型时是用户ID；role/dept_leader 交给组织架构解析，可能为空 */
    private Long assigneeValue;

    public String getNodeName() {
        return nodeName;
    }

    public void setNodeName(String nodeName) {
        this.nodeName = nodeName;
    }

    public String getAssigneeType() {
        return assigneeType;
    }

    public void setAssigneeType(String assigneeType) {
        this.assigneeType = assigneeType;
    }

    public Long getAssigneeValue() {
        return assigneeValue;
    }

    public void setAssigneeValue(Long assigneeValue) {
        this.assigneeValue = assigneeValue;
    }
}
