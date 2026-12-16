package com.huisong.workflow.dto;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 发起流程命令。
 *
 * 业务方只管把 bizType/bizId/title/变量给我，节点怎么走由流程定义决定。
 *
 * @author 老周
 * @since 2026-10-08
 */
public class StartFlowCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程标识，对应 yc_wf_def.def_key */
    private String flowKey;

    /** 业务类型：contract / leave / expense ... */
    private String bizType;

    /** 业务单据ID */
    private Long bizId;

    /** 流程标题，待办列表展示用 */
    private String title;

    /** 流程变量，供条件分支/审批人解析用 */
    private Map<String, Object> variables = new HashMap<>();

    public String getFlowKey() {
        return flowKey;
    }

    public void setFlowKey(String flowKey) {
        this.flowKey = flowKey;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public Long getBizId() {
        return bizId;
    }

    public void setBizId(Long bizId) {
        this.bizId = bizId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Map<String, Object> getVariables() {
        return variables;
    }

    public void setVariables(Map<String, Object> variables) {
        this.variables = variables;
    }
}
