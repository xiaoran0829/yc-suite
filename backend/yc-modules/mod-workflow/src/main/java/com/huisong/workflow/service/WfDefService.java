package com.huisong.workflow.service;

import com.huisong.common.core.PageResult;
import com.huisong.workflow.dto.WfDefQuery;
import com.huisong.workflow.dto.WfDefSaveCmd;
import com.huisong.workflow.dto.WfDefValidateResult;
import com.huisong.workflow.entity.WfDef;

import java.util.List;

/**
 * 流程定义（WfDef）管理接口 —— P1：CRUD + 可视化线性 + def_version 版本锁。
 *
 * 版本模型（yc_wf_def 每行是一个不可变版本快照，status：0草稿 / 1已发布 / 2已停用）：
 * - 新建：def_key 首版 = 版本 1，草稿；
 * - 编辑：只改「草稿」，已发布版本不可变；没有草稿时自动开一个新草稿（max+1）；
 * - 发布：把草稿内容落成一个**新版本**（max+1，status=1，记录发布人/时间），
 *   同 key 旧的已发布版本降为「已停用」；保证 (def_key, version) 唯一。
 *
 * 注意：本接口只动定义本体，不碰引擎推进（P2）；实例版本锁在 {@code WorkflowService} 里生效。
 *
 * @author 老周
 * @since 2026-10-14
 */
public interface WfDefService {

    /** 定义列表：每个 def_key 只出一行（最高版本），内存分页。 */
    PageResult<WfDef> page(WfDefQuery query);

    /** 新建定义（版本 1，草稿）。 */
    WfDef create(WfDefSaveCmd cmd);

    /**
     * 查看定义。
     *
     * @param version 指定版本；为空取该 def_key 的最高版本
     */
    WfDef detail(String defKey, Integer version);

    /** 编辑草稿（无草稿则新开一版草稿，内容取命令体）。 */
    WfDef update(String defKey, WfDefSaveCmd cmd);

    /**
     * 发布：产生新版本。
     *
     * @param version 指定要发布的草稿版本；为空取最高草稿版本
     * @return 新发布的版本行
     */
    WfDef publish(String defKey, Integer version);

    /** 版本历史（含草稿/停用），按版本倒序。 */
    List<WfDef> versions(String defKey);

    /**
     * 预检：不抛异常、不写库，返回行级错误列表。
     * override 为空时校验库里该 def_key 的最新版本内容。
     */
    WfDefValidateResult validate(String defKey, WfDefSaveCmd override);

    /**
     * 存量回填：把 def_version 为空的在途实例，按 def_key 填上当前已发布版本号。
     * 幂等：只处理 def_version IS NULL 的行，二次执行零变更。
     * 与迁移 {@code V20261014093000__wf_def_graph_v2.sql} 里的回填 UPDATE 同口径，
     * 供窗口内 DBA 迁移之外、需要二次兜底时手工调用。
     *
     * @return 实际更新行数
     */
    int backfillInstanceDefVersion();
}
