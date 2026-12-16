package com.huisong.oa.service;

import com.huisong.common.core.PageResult;
import com.huisong.oa.entity.OaVehicle;
import com.huisong.oa.entity.OaVehicleApply;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 用车服务。
 *
 * @author 技术线
 * @since 2026-12-12
 */
public interface VehicleService {

    List<OaVehicle> vehicles();

    Long saveVehicle(OaVehicle v);

    void removeVehicle(Long id);

    PageResult<OaVehicleApply> applyPage(Integer status, Long applicantId, int pageNum, int pageSize);

    /** 提交用车申请 */
    Long apply(OaVehicleApply apply, Long operatorId);

    /** 派车（指派车辆与司机），校验车辆在时间上不冲突 */
    void dispatch(Long id, Long vehicleId, Long driverId, Long operatorId);

    /** 出车 */
    void depart(Long id, Long operatorId);

    /** 归队（登记里程） */
    void returnBack(Long id, BigDecimal mileage, Long operatorId);

    void cancel(Long id, String reason, Long operatorId);

    /** 我的用车 */
    List<OaVehicleApply> mine(Long userId);

    /** 到期提醒：保险/年检 30 天内 */
    Map<String, Object> reminders();
}
