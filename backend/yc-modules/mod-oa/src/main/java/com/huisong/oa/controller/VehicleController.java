package com.huisong.oa.controller;

import com.huisong.common.core.PageResult;
import com.huisong.common.core.R;
import com.huisong.framework.security.SecurityUtils;
import com.huisong.oa.entity.OaVehicle;
import com.huisong.oa.entity.OaVehicleApply;
import com.huisong.oa.service.VehicleService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 用车接口。
 *
 * @author 技术线
 * @since 2026-12-12
 */
@RestController
@RequestMapping("/api/v1/oa/vehicles")
public class VehicleController {

    private final VehicleService vehService;

    public VehicleController(VehicleService vehService) {
        this.vehService = vehService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('oa:veh:list')")
    public R<List<OaVehicle>> vehicles() {
        return R.ok(vehService.vehicles());
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('oa:veh:add')")
    public R<Long> saveVehicle(@RequestBody OaVehicle v) {
        return R.ok(vehService.saveVehicle(v));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('oa:veh:add')")
    public R<Void> removeVehicle(@PathVariable Long id) {
        vehService.removeVehicle(id);
        return R.ok();
    }

    @GetMapping("/applies")
    @PreAuthorize("@ss.hasPermi('oa:veh:list')")
    public R<PageResult<OaVehicleApply>> applies(@RequestParam(required = false) Integer status,
                                                 @RequestParam(required = false) Long applicantId,
                                                 @RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize) {
        return R.ok(vehService.applyPage(status, applicantId, pageNum, pageSize));
    }

    @GetMapping("/applies/mine")
    public R<List<OaVehicleApply>> mine() {
        return R.ok(vehService.mine(SecurityUtils.currentUserId()));
    }

    @PostMapping("/applies")
    @PreAuthorize("@ss.hasPermi('oa:veh:apply')")
    public R<Long> apply(@RequestBody OaVehicleApply apply) {
        return R.ok(vehService.apply(apply, SecurityUtils.currentUserId()));
    }

    @PostMapping("/applies/{id}/dispatch")
    @PreAuthorize("@ss.hasPermi('oa:veh:dispatch')")
    public R<Void> dispatch(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Long vehicleId = body.get("vehicleId") == null ? null : Long.valueOf(body.get("vehicleId").toString());
        Long driverId = body.get("driverId") == null ? null : Long.valueOf(body.get("driverId").toString());
        vehService.dispatch(id, vehicleId, driverId, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/applies/{id}/depart")
    @PreAuthorize("@ss.hasPermi('oa:veh:dispatch')")
    public R<Void> depart(@PathVariable Long id) {
        vehService.depart(id, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/applies/{id}/return")
    @PreAuthorize("@ss.hasPermi('oa:veh:return')")
    public R<Void> returnBack(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        BigDecimal mileage = body == null || body.get("mileage") == null
                ? null : new BigDecimal(body.get("mileage").toString());
        vehService.returnBack(id, mileage, SecurityUtils.currentUserId());
        return R.ok();
    }

    @PostMapping("/applies/{id}/cancel")
    @PreAuthorize("@ss.hasPermi('oa:veh:apply')")
    public R<Void> cancel(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        vehService.cancel(id, body == null ? null : body.get("reason"), SecurityUtils.currentUserId());
        return R.ok();
    }

    @GetMapping("/reminders")
    @PreAuthorize("@ss.hasPermi('oa:veh:list')")
    public R<Map<String, Object>> reminders() {
        return R.ok(vehService.reminders());
    }
}
