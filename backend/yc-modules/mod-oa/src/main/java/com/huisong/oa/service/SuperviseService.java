package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaSupervise;
import com.huisong.oa.entity.OaSuperviseLog;

import java.util.List;
import java.util.Map;

/**
 * 督查督办服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface SuperviseService {

    PageResult<OaSupervise> page(String title, Integer status, Long ownerId, Boolean overdueOnly,
                                 int pageNum, int pageSize);

    OaSupervise detail(Long id);

    /** 立项 */
    Long create(OaSupervise sp, Long operatorId);

    /** 更新进度（0-100），100 自动办结 */
    void updateProgress(Long id, int progress, String note, Long operatorId);

    /** 催办 */
    void urge(Long id, String note, Long operatorId);

    /** 办结 */
    void finish(Long id, String result, Long operatorId);

    /** 取消 */
    void cancel(Long id, String reason, Long operatorId);

    /** 流转记录 */
    List<OaSuperviseLog> logs(Long id);

    /** 我的督办（我负责或我交办） */
    List<OaSupervise> mine(Long userId);

    /** 概览统计 */
    Map<String, Object> overview();
}
