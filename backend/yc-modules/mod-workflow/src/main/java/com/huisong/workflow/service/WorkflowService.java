package com.huisong.workflow.service;

import com.huisong.common.core.PageResult;
import com.huisong.workflow.dto.StartFlowCmd;
import com.huisong.workflow.dto.TodoQuery;
import com.huisong.workflow.dto.WfTaskVO;
import com.huisong.workflow.entity.WfRecord;

import java.util.List;

/**
 * 工作流对外接口。
 *
 * 业务模块（合同/OA）只依赖它发起和审批，不直接碰 workflow 的表。
 *
 * @author 老周
 * @since 2026-10-08
 */
public interface WorkflowService {

    /**
     * 发起流程实例，并生成第一个节点的待办。
     *
     * @param cmd 发起参数
     * @return 流程实例ID
     */
    Long start(StartFlowCmd cmd);

    /**
     * 审批任务。
     *
     * @param taskId  任务ID
     * @param action  agree/reject
     * @param opinion 审批意见
     */
    void handle(Long taskId, String action, String opinion);

    /**
     * 退回：退到直接父节点并重开待办（M3 U3）。实例仍保持审批中。
     *
     * @param taskId  当前任务ID
     * @param opinion 退回意见
     */
    void returnTask(Long taskId, String opinion);

    /**
     * 转办：把待办换个人处理，任务仍留在待办池里。
     *
     * @param taskId       任务ID
     * @param targetUserId 接办人
     * @param opinion      转办说明
     */
    void transfer(Long taskId, Long targetUserId, String opinion);

    /**
     * 撤销流程：发起人撤回，未处理的待办一并关闭。
     *
     * @param instanceId 流程实例ID
     * @param operatorId 操作人
     */
    void revoke(Long instanceId, Long operatorId);

    /**
     * 按业务单据撤销：业务表没存 instance_id 时用（如合同），
     * 由流程侧按 biz_type + biz_id 反查审批中的实例。
     *
     * @return 找到并撤销返回 true；该单据当前没有审批中的流程返回 false
     */
    boolean revokeByBiz(String bizType, Long bizId);

    /** 我的待办 */
    PageResult<WfTaskVO> pageTodo(TodoQuery query, Long userId);

    /** 待办按业务类型计数（全部/oa_apply/contract/purchase），审批中心业务分类 tab 角标用 */
    java.util.Map<String, Long> todoCounts(Long userId);

    /** 我的已办 */
    PageResult<WfTaskVO> pageDone(TodoQuery query, Long userId);

    /** 某条流程的流转记录（时间线） */
    List<WfRecord> listRecords(Long instanceId);

    /**
     * 流程结果回调业务方（通过后再执行业务动作，如合同生效）。
     */
    void callback(Long instanceId, boolean pass);
}
