package com.huisong.workflow.dto;

import java.io.Serializable;

/**
 * 流程定义保存命令（新建 / 编辑草稿共用）。
 *
 * {@code defKey} 仅新建时使用；编辑走路径变量里的 defKey，不以后端体为准，
 * 免得前端改错 key 把别的定义改掉。
 *
 * @author 老周
 * @since 2026-10-14
 */
public class WfDefSaveCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 流程标识，对应 yc_wf_def.def_key */
    private String defKey;

    /** 流程名称 */
    private String defName;

    /** 绑定业务类型：contract / oa_apply ... */
    private String bizType;

    /** 线性节点配置（JSON 数组） */
    private String nodeJson;

    /** 可视化流程图（JSON 对象，nodes/edges），可为空 */
    private String graphJson;

    /** 备注 */
    private String remark;

    public String getDefKey() {
        return defKey;
    }

    public void setDefKey(String defKey) {
        this.defKey = defKey;
    }

    public String getDefName() {
        return defName;
    }

    public void setDefName(String defName) {
        this.defName = defName;
    }

    public String getBizType() {
        return bizType;
    }

    public void setBizType(String bizType) {
        this.bizType = bizType;
    }

    public String getNodeJson() {
        return nodeJson;
    }

    public void setNodeJson(String nodeJson) {
        this.nodeJson = nodeJson;
    }

    public String getGraphJson() {
        return graphJson;
    }

    public void setGraphJson(String graphJson) {
        this.graphJson = graphJson;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
