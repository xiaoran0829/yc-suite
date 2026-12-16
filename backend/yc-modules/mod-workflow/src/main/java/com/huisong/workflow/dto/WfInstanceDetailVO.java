package com.huisong.workflow.dto;

import com.huisong.workflow.entity.WfRecord;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * {@code GET /wf/instances/{id}} 返回体（卡 §14.1 四段 + U2 的 {@code defMissing}/{@code graph}）。
 *
 * <p><b>硬约束</b>：顶层四段 {@code instance/nodes/tasks/records} 段内扁平、不把 task 嵌进 node；
 * 空段返回 {@code []} 而非 null；唯一子数组是 {@code nodes[].assignees}（{@code {id,name}}）。</p>
 *
 * <p><b>本提交（U2 #1）范围</b>：只保证 L7 的孤儿口径可跑——{@code defMissing=true} 时
 * {@code graph=null}、{@code nodes=[]}，{@code records[]}/{@code tasks[]} 照常。
 * {@code assignees[].name} / {@code startByName} 用 {@code WfPeopleMapper} 批量取；
 * {@code records} 暂返回实体（{@code WfRecordVO} 的 operatorName 口径归 U3）；
 * {@code tasks} 暂返回现有 {@code WfTaskVO}（内联 can* 字段归 U3 先提 VO commit）。</p>
 *
 * @author 老周
 * @since 2026-10-20
 */
public class WfInstanceDetailVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 实例头（段 1）。 */
    private Instance instance;

    /** 实例锁定版本的图（{@code GraphModel}）；孤儿实例为 {@code null}（L7-1 字面）。 */
    private Object graph;

    /** 流程定义是否缺失（孤儿实例）。true 时 {@code graph=null}、{@code nodes=[]}。 */
    private boolean defMissing;

    /** 节点段（孤儿实例为 {@code []}）。 */
    private List<Node> nodes = new ArrayList<>();

    /** 任务段：{@code WfTaskVO}（与待办列表同一 VO，前端一个类型用到底）。 */
    private List<WfTaskVO> tasks = new ArrayList<>();

    /** 流转记录段。 */
    private List<WfRecord> records = new ArrayList<>();

    public Instance getInstance() {
        return instance;
    }

    public void setInstance(Instance instance) {
        this.instance = instance;
    }

    public Object getGraph() {
        return graph;
    }

    public void setGraph(Object graph) {
        this.graph = graph;
    }

    public boolean isDefMissing() {
        return defMissing;
    }

    public void setDefMissing(boolean defMissing) {
        this.defMissing = defMissing;
    }

    public List<Node> getNodes() {
        return nodes;
    }

    public void setNodes(List<Node> nodes) {
        this.nodes = nodes == null ? Collections.emptyList() : nodes;
    }

    public List<WfTaskVO> getTasks() {
        return tasks;
    }

    public void setTasks(List<WfTaskVO> tasks) {
        this.tasks = tasks == null ? Collections.emptyList() : tasks;
    }

    public List<WfRecord> getRecords() {
        return records;
    }

    public void setRecords(List<WfRecord> records) {
        this.records = records == null ? Collections.emptyList() : records;
    }

    /** 实例头（卡 §14.1 段 1）。 */
    public static class Instance implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;

        private String defKey;

        private String defName;

        private Integer defVersion;

        private String bizType;

        private Long bizId;

        private String title;

        private Long startBy;

        private String startByName;

        /** 发起时快照（{@code vars_json._sys.startByDeptId}），不实时查 sys_user。 */
        private Long startByDeptId;

        private Integer status;

        /** 呈现用小字（卡 §18.1）：审批中/已通过/已驳回/已撤销。 */
        private String statusText;

        private String currentNodeKey;

        private String currentNodeName;

        private LocalDateTime startTime;

        private LocalDateTime endTime;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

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

        public Integer getDefVersion() {
            return defVersion;
        }

        public void setDefVersion(Integer defVersion) {
            this.defVersion = defVersion;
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

        public Long getStartBy() {
            return startBy;
        }

        public void setStartBy(Long startBy) {
            this.startBy = startBy;
        }

        public String getStartByName() {
            return startByName;
        }

        public void setStartByName(String startByName) {
            this.startByName = startByName;
        }

        public Long getStartByDeptId() {
            return startByDeptId;
        }

        public void setStartByDeptId(Long startByDeptId) {
            this.startByDeptId = startByDeptId;
        }

        public Integer getStatus() {
            return status;
        }

        public void setStatus(Integer status) {
            this.status = status;
        }

        public String getStatusText() {
            return statusText;
        }

        public void setStatusText(String statusText) {
            this.statusText = statusText;
        }

        public String getCurrentNodeKey() {
            return currentNodeKey;
        }

        public void setCurrentNodeKey(String currentNodeKey) {
            this.currentNodeKey = currentNodeKey;
        }

        public String getCurrentNodeName() {
            return currentNodeName;
        }

        public void setCurrentNodeName(String currentNodeName) {
            this.currentNodeName = currentNodeName;
        }

        public LocalDateTime getStartTime() {
            return startTime;
        }

        public void setStartTime(LocalDateTime startTime) {
            this.startTime = startTime;
        }

        public LocalDateTime getEndTime() {
            return endTime;
        }

        public void setEndTime(LocalDateTime endTime) {
            this.endTime = endTime;
        }
    }

    /** 节点段（卡 §14.1 段 2）；{@code status} 是字符串四值，前端直渲不做数字映射。 */
    public static class Node implements Serializable {

        private static final long serialVersionUID = 1L;

        private String nodeKey;

        private String nodeName;

        private String nodeType;

        private String status;

        private LocalDateTime enteredAt;

        private LocalDateTime finishedAt;

        private Integer pendingCount;

        private List<Assignee> assignees = new ArrayList<>();

        public String getNodeKey() {
            return nodeKey;
        }

        public void setNodeKey(String nodeKey) {
            this.nodeKey = nodeKey;
        }

        public String getNodeName() {
            return nodeName;
        }

        public void setNodeName(String nodeName) {
            this.nodeName = nodeName;
        }

        public String getNodeType() {
            return nodeType;
        }

        public void setNodeType(String nodeType) {
            this.nodeType = nodeType;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }

        public LocalDateTime getEnteredAt() {
            return enteredAt;
        }

        public void setEnteredAt(LocalDateTime enteredAt) {
            this.enteredAt = enteredAt;
        }

        public LocalDateTime getFinishedAt() {
            return finishedAt;
        }

        public void setFinishedAt(LocalDateTime finishedAt) {
            this.finishedAt = finishedAt;
        }

        public Integer getPendingCount() {
            return pendingCount;
        }

        public void setPendingCount(Integer pendingCount) {
            this.pendingCount = pendingCount;
        }

        public List<Assignee> getAssignees() {
            return assignees;
        }

        public void setAssignees(List<Assignee> assignees) {
            this.assignees = assignees == null ? Collections.emptyList() : assignees;
        }
    }

    /** 处理人（卡 §14.1 硬约束：{@code {id,name}}，不是 assigneeId/assigneeName）。 */
    public static class Assignee implements Serializable {

        private static final long serialVersionUID = 1L;

        private Long id;

        private String name;

        public Assignee() {
        }

        public Assignee(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }
}
