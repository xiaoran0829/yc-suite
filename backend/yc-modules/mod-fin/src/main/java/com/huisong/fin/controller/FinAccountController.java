package com.huisong.fin.controller;

import com.huisong.common.core.R;
import com.huisong.fin.entity.FinAccount;
import com.huisong.fin.service.FinAccountService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 会计科目接口。
 *
 * @author 技术线
 * @since 2026-12-11
 */
@RestController
@RequestMapping("/api/v1/fin/accounts")
public class FinAccountController {

    private final FinAccountService accountService;

    public FinAccountController(FinAccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermi('fin:account:list')")
    public R<List<FinAccount>> tree(@RequestParam(required = false) String category) {
        return R.ok(accountService.tree(category));
    }

    @GetMapping("/detail")
    @PreAuthorize("@ss.hasPermi('fin:account:list')")
    public R<List<FinAccount>> detail(@RequestParam(required = false) String category) {
        return R.ok(accountService.detailAccounts(category));
    }

    @PostMapping
    @PreAuthorize("@ss.hasPermi('fin:account:add')")
    public R<Long> create(@RequestBody FinAccount account) {
        return R.ok(accountService.create(account));
    }

    @PutMapping
    @PreAuthorize("@ss.hasPermi('fin:account:edit')")
    public R<Void> update(@RequestBody FinAccount account) {
        accountService.update(account);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@ss.hasPermi('fin:account:edit')")
    public R<Void> remove(@PathVariable Long id) {
        accountService.remove(id);
        return R.ok();
    }
}
