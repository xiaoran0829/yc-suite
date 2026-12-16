package com.huisong.oa.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.huisong.common.core.PageResult;
import com.huisong.common.exception.BizException;
import com.huisong.oa.entity.OaVehicle;
import com.huisong.oa.entity.OaVehicleApply;
import com.huisong.oa.mapper.OaVehicleApplyMapper;
import com.huisong.oa.mapper.OaVehicleMapper;
import com.huisong.oa.service.VehicleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用车服务实现。
 *
 * <p>派车校验：同一车辆在申请时间段内不能有其它未归队的派车单。
 * 判定逻辑与会议室一致（start &lt; other.end AND end &gt; other.start）。</p>
 *
 * @author 技术线
 * @since 2026-12-12
 */
@Service
public class VehicleServiceImpl implements VehicleService {

    private static final int VS_FREE = 0;
    private static final int VS_OUT = 1;

    private static final int AS_WAIT = 0;
    private static final int AS_DISPATCHED = 1;
    private static final int AS_OUT = 2;
    private static final int AS_DONE = 3;
    private static final int AS_CANCELED = 4;

    private final OaVehicleMapper vehMapper;
    private final OaVehicleApplyMapper applyMapper;

    public VehicleServiceImpl(OaVehicleMapper vehMapper, OaVehicleApplyMapper applyMapper) {
        this.vehMapper = vehMapper;
        this.applyMapper = applyMapper;
    }

    @Override
    public List<OaVehicle> vehicles() {
        List<OaVehicle> list = vehMapper.selectList(new LambdaQueryWrapper<OaVehicle>()
                .orderByAsc(OaVehicle::getPlateNo));
        LocalDate soon = LocalDate.now().plusDays(30);
        for (OaVehicle v : list) {
            v.setInsuranceSoon(v.getInsuranceDue() != null && !v.getInsuranceDue().isAfter(soon));
            v.setInspectionSoon(v.getInspectionDue() != null && !v.getInspectionDue().isAfter(soon));
        }
        return list;
    }

    @Override
    public Long saveVehicle(OaVehicle v) {
        if (!StringUtils.hasText(v.getPlateNo())) {
            throw new BizException(400, "车牌号不能为空");
        }
        if (v.getId() == null) {
            Long dup = vehMapper.selectCount(new LambdaQueryWrapper<OaVehicle>()
                    .eq(OaVehicle::getPlateNo, v.getPlateNo()));
            if (dup != null && dup > 0) {
                throw new BizException(409, "车牌号已存在：" + v.getPlateNo());
            }
            v.setStatus(VS_FREE);
            v.setTenantId(0L);
            v.setCreateTime(LocalDateTime.now());
            v.setUpdateTime(LocalDateTime.now());
            v.setDelFlag(0);
            vehMapper.insert(v);
            return v.getId();
        }
        vehMapper.updateById(v);
        return v.getId();
    }

    @Override
    public void removeVehicle(Long id) {
        OaVehicle v = vehMapper.selectById(id);
        if (v == null) {
            throw new BizException(404, "车辆不存在");
        }
        if (Integer.valueOf(VS_OUT).equals(v.getStatus())) {
            throw new BizException(409, "车辆出车中，不能删除");
        }
        vehMapper.deleteById(id);
    }

    @Override
    public PageResult<OaVehicleApply> applyPage(Integer status, Long applicantId, int pageNum, int pageSize) {
        LambdaQueryWrapper<OaVehicleApply> w = new LambdaQueryWrapper<>();
        if (status != null) {
            w.eq(OaVehicleApply::getStatus, status);
        }
        if (applicantId != null) {
            w.eq(OaVehicleApply::getApplicantId, applicantId);
        }
        w.orderByDesc(OaVehicleApply::getCreateTime);
        Page<OaVehicleApply> p = applyMapper.selectPage(new Page<>(pageNum, pageSize), w);
        fillPlates(p.getRecords());
        return PageResult.of(p.getTotal(), pageNum, pageSize, p.getRecords());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long apply(OaVehicleApply apply, Long operatorId) {
        if (!StringUtils.hasText(apply.getReason())) {
            throw new BizException(400, "请填写用车事由");
        }
        if (!StringUtils.hasText(apply.getDestination())) {
            throw new BizException(400, "请填写目的地");
        }
        if (apply.getStartTime() == null || apply.getEndTime() == null) {
            throw new BizException(400, "请选择用车时间");
        }
        if (!apply.getEndTime().isAfter(apply.getStartTime())) {
            throw new BizException(400, "结束时间必须晚于开始时间");
        }
        apply.setApplyNo(nextNo());
        apply.setApplicantId(operatorId);
        apply.setStatus(AS_WAIT);
        apply.setPassengers(apply.getPassengers() == null || apply.getPassengers() <= 0 ? 1 : apply.getPassengers());
        apply.setTenantId(0L);
        apply.setCreateTime(LocalDateTime.now());
        apply.setUpdateTime(LocalDateTime.now());
        apply.setDelFlag(0);
        applyMapper.insert(apply);
        return apply.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dispatch(Long id, Long vehicleId, Long driverId, Long operatorId) {
        OaVehicleApply a = mustGet(id);
        if (!Integer.valueOf(AS_WAIT).equals(a.getStatus())) {
            throw new BizException(409, "只有待派车的申请可以派车");
        }
        if (vehicleId == null) {
            throw new BizException(400, "请选择车辆");
        }
        OaVehicle v = vehMapper.selectById(vehicleId);
        if (v == null) {
            throw new BizException(404, "车辆不存在");
        }
        // 时段冲突校验
        Long conflict = applyMapper.selectCount(new LambdaQueryWrapper<OaVehicleApply>()
                .eq(OaVehicleApply::getVehicleId, vehicleId)
                .in(OaVehicleApply::getStatus, AS_DISPATCHED, AS_OUT)
                .lt(OaVehicleApply::getStartTime, a.getEndTime())
                .gt(OaVehicleApply::getEndTime, a.getStartTime()));
        if (conflict != null && conflict > 0) {
            throw new BizException(409, "该车辆在此时段已有派车安排");
        }
        OaVehicleApply upd = new OaVehicleApply();
        upd.setId(id);
        upd.setVehicleId(vehicleId);
        upd.setDriverId(driverId);
        upd.setStatus(AS_DISPATCHED);
        upd.setDispatcherId(operatorId);
        upd.setDispatchTime(LocalDateTime.now());
        upd.setUpdateTime(LocalDateTime.now());
        applyMapper.updateById(upd);
    }

    @Override
    public void depart(Long id, Long operatorId) {
        OaVehicleApply a = mustGet(id);
        if (!Integer.valueOf(AS_DISPATCHED).equals(a.getStatus())) {
            throw new BizException(409, "只有已派车的申请可以出车");
        }
        OaVehicleApply upd = new OaVehicleApply();
        upd.setId(id);
        upd.setStatus(AS_OUT);
        upd.setUpdateTime(LocalDateTime.now());
        applyMapper.updateById(upd);

        OaVehicle v = new OaVehicle();
        v.setId(a.getVehicleId());
        v.setStatus(VS_OUT);
        vehMapper.updateById(v);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnBack(Long id, BigDecimal mileage, Long operatorId) {
        OaVehicleApply a = mustGet(id);
        if (!Integer.valueOf(AS_OUT).equals(a.getStatus())) {
            throw new BizException(409, "只有出车中的申请可以归队");
        }
        OaVehicleApply upd = new OaVehicleApply();
        upd.setId(id);
        upd.setStatus(AS_DONE);
        upd.setReturnTime(LocalDateTime.now());
        upd.setMileage(mileage);
        upd.setUpdateTime(LocalDateTime.now());
        applyMapper.updateById(upd);

        OaVehicle v = vehMapper.selectById(a.getVehicleId());
        if (v != null) {
            OaVehicle vu = new OaVehicle();
            vu.setId(v.getId());
            vu.setStatus(VS_FREE);
            if (mileage != null) {
                BigDecimal cur = v.getCurrentMileage() == null ? BigDecimal.ZERO : v.getCurrentMileage();
                vu.setCurrentMileage(cur.add(mileage));
            }
            vehMapper.updateById(vu);
        }
    }

    @Override
    public void cancel(Long id, String reason, Long operatorId) {
        OaVehicleApply a = mustGet(id);
        if (Integer.valueOf(AS_DONE).equals(a.getStatus())) {
            throw new BizException(409, "已完成的用车不能取消");
        }
        OaVehicleApply upd = new OaVehicleApply();
        upd.setId(id);
        upd.setStatus(AS_CANCELED);
        upd.setRemark(reason);
        upd.setUpdateTime(LocalDateTime.now());
        applyMapper.updateById(upd);
    }

    @Override
    public List<OaVehicleApply> mine(Long userId) {
        List<OaVehicleApply> list = applyMapper.selectList(new LambdaQueryWrapper<OaVehicleApply>()
                .eq(OaVehicleApply::getApplicantId, userId)
                .orderByDesc(OaVehicleApply::getCreateTime));
        fillPlates(list);
        return list;
    }

    @Override
    public Map<String, Object> reminders() {
        LocalDate soon = LocalDate.now().plusDays(30);
        List<OaVehicle> insurance = vehMapper.selectList(new LambdaQueryWrapper<OaVehicle>()
                .isNotNull(OaVehicle::getInsuranceDue)
                .le(OaVehicle::getInsuranceDue, soon));
        List<OaVehicle> inspection = vehMapper.selectList(new LambdaQueryWrapper<OaVehicle>()
                .isNotNull(OaVehicle::getInspectionDue)
                .le(OaVehicle::getInspectionDue, soon));
        Map<String, Object> m = new HashMap<>();
        m.put("insurance", insurance.stream().map(OaVehicle::getPlateNo).collect(Collectors.toList()));
        m.put("inspection", inspection.stream().map(OaVehicle::getPlateNo).collect(Collectors.toList()));
        return m;
    }

    // ---------- 内部 ----------

    private void fillPlates(List<OaVehicleApply> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        Map<Long, String> map = vehicles().stream()
                .collect(Collectors.toMap(OaVehicle::getId, OaVehicle::getPlateNo, (a, b) -> a));
        for (OaVehicleApply a : list) {
            if (a.getVehicleId() != null) {
                a.setVehiclePlate(map.get(a.getVehicleId()));
            }
        }
    }

    private OaVehicleApply mustGet(Long id) {
        OaVehicleApply a = applyMapper.selectById(id);
        if (a == null) {
            throw new BizException(404, "用车申请不存在");
        }
        return a;
    }

    private String nextNo() {
        String prefix = "YC" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "-";
        Long n = applyMapper.selectCount(new LambdaQueryWrapper<OaVehicleApply>()
                .likeRight(OaVehicleApply::getApplyNo, prefix));
        return prefix + String.format("%04d", (n == null ? 0 : n) + 1);
    }
}
