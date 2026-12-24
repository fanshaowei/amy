package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.UserRechargeOrder;
import com.amy.shopadmin.domain.entity.UserWithdrawApply;
import com.amy.shopadmin.service.FinanceFundsService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 财务 - 会员资金管理（严格对齐 Tigshop adminapi）
 * finance/accountPanel（资金总览）、finance/userWithdrawApply（提现管理）、finance/userRechargeOrder（充值管理）。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/finance")
public class AdminFinanceController extends BaseController {

    private final FinanceFundsService financeFundsService;

    // ==================== 资金总览 ====================

    /** 对齐 AccountPanel::list：search_start_date / search_end_date */
    @RequiresPermissions("shop:accountPanel:list")
    @GetMapping("/accountPanel/list")
    public R<Map<String, Object>> accountPanelList(
            @RequestParam(name = "search_start_date", required = false) String startSnake,
            @RequestParam(name = "searchStartDate", required = false) String startCamel,
            @RequestParam(name = "search_end_date", required = false) String endSnake,
            @RequestParam(name = "searchEndDate", required = false) String endCamel) {
        String start = hasText(startSnake) ? startSnake : startCamel;
        String end = hasText(endSnake) ? endSnake : endCamel;
        return R.ok(financeFundsService.accountPanel(start, end));
    }

    // ==================== 提现管理 ====================

    /** 对齐 UserWithdrawApply::list */
    @RequiresPermissions("shop:userWithdrawApply:list")
    @GetMapping("/userWithdrawApply/list")
    public R<TableDataInfo> withdrawList(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(name = "userId", required = false) Integer userIdCamel,
            @RequestParam(name = "user_id", required = false) Integer userIdSnake,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "15") Integer size,
            @RequestParam(name = "sortField", required = false) String sortFieldCamel,
            @RequestParam(name = "sort_field", required = false) String sortFieldSnake,
            @RequestParam(name = "sortOrder", required = false) String sortOrderCamel,
            @RequestParam(name = "sort_order", required = false) String sortOrderSnake) {
        Integer statusVal = parseInt(status, -1);
        Integer userId = userIdCamel != null ? userIdCamel : userIdSnake;
        String sortField = hasText(sortFieldSnake) ? sortFieldSnake : sortFieldCamel;
        String sortOrder = hasText(sortOrderSnake) ? sortOrderSnake : sortOrderCamel;
        Page<UserWithdrawApply> res = financeFundsService.listWithdraw(
                keyword, statusVal, userId, safePage(page), safeSize(size), sortField, sortOrder);
        return R.ok(new TableDataInfo(res.getRecords(), res.getTotal()));
    }

    /** 对齐 UserWithdrawApply::detail */
    @RequiresPermissions("shop:userWithdrawApply:query")
    @GetMapping("/userWithdrawApply/detail")
    public R<UserWithdrawApply> withdrawDetail(@RequestParam(defaultValue = "0") Integer id) {
        try {
            return R.ok(financeFundsService.detailWithdraw(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserWithdrawApply::create */
    @RequiresPermissions("shop:userWithdrawApply:add")
    @Log(title = "提现申请-create", businessType = BusinessType.INSERT)
    @PostMapping("/userWithdrawApply/create")
    public R<Boolean> withdrawCreate(@RequestBody(required = false) Map<String, Object> body) {
        try {
            financeFundsService.createWithdraw(body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserWithdrawApply::update */
    @RequiresPermissions("shop:userWithdrawApply:edit")
    @Log(title = "提现申请-update", businessType = BusinessType.UPDATE)
    @PostMapping("/userWithdrawApply/update")
    public R<Boolean> withdrawUpdate(@RequestBody(required = false) Map<String, Object> body) {
        try {
            financeFundsService.updateWithdraw(body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserWithdrawApply::del */
    @RequiresPermissions("shop:userWithdrawApply:remove")
    @Log(title = "提现申请-del", businessType = BusinessType.DELETE)
    @PostMapping("/userWithdrawApply/del")
    public R<Boolean> withdrawDel(@RequestParam(required = false) Integer id) {
        try {
            financeFundsService.deleteWithdraw(id);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserWithdrawApply::batch（仅 type=del） */
    @RequiresPermissions("shop:userWithdrawApply:remove")
    @Log(title = "提现申请-batch", businessType = BusinessType.DELETE)
    @PostMapping("/userWithdrawApply/batch")
    public R<Boolean> withdrawBatch(@RequestParam(required = false) List<Integer> ids,
                                    @RequestParam(required = false, defaultValue = "del") String type) {
        try {
            financeFundsService.batchDeleteWithdraw(ids, type);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 充值管理 ====================

    /** 对齐 UserRechargeOrder::list */
    @RequiresPermissions("shop:userRechargeOrder:list")
    @GetMapping("/userRechargeOrder/list")
    public R<TableDataInfo> rechargeList(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(name = "userId", required = false) Integer userIdCamel,
            @RequestParam(name = "user_id", required = false) Integer userIdSnake,
            @RequestParam(required = false, defaultValue = "1") Integer page,
            @RequestParam(required = false, defaultValue = "15") Integer size,
            @RequestParam(name = "sortField", required = false) String sortFieldCamel,
            @RequestParam(name = "sort_field", required = false) String sortFieldSnake,
            @RequestParam(name = "sortOrder", required = false) String sortOrderCamel,
            @RequestParam(name = "sort_order", required = false) String sortOrderSnake) {
        Integer statusVal = parseInt(status, -1);
        Integer userId = userIdCamel != null ? userIdCamel : userIdSnake;
        String sortField = hasText(sortFieldSnake) ? sortFieldSnake : sortFieldCamel;
        String sortOrder = hasText(sortOrderSnake) ? sortOrderSnake : sortOrderCamel;
        Page<UserRechargeOrder> res = financeFundsService.listRecharge(
                keyword, statusVal, userId, safePage(page), safeSize(size), sortField, sortOrder);
        return R.ok(new TableDataInfo(res.getRecords(), res.getTotal()));
    }

    /** 对齐 UserRechargeOrder::detail */
    @RequiresPermissions("shop:userRechargeOrder:query")
    @GetMapping("/userRechargeOrder/detail")
    public R<UserRechargeOrder> rechargeDetail(@RequestParam(defaultValue = "0") Integer id) {
        try {
            return R.ok(financeFundsService.detailRecharge(id));
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserRechargeOrder::create */
    @RequiresPermissions("shop:userRechargeOrder:add")
    @Log(title = "充值申请-create", businessType = BusinessType.INSERT)
    @PostMapping("/userRechargeOrder/create")
    public R<Boolean> rechargeCreate(@RequestBody(required = false) Map<String, Object> body) {
        try {
            financeFundsService.createRecharge(body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserRechargeOrder::update */
    @RequiresPermissions("shop:userRechargeOrder:edit")
    @Log(title = "充值申请-update", businessType = BusinessType.UPDATE)
    @PostMapping("/userRechargeOrder/update")
    public R<Boolean> rechargeUpdate(@RequestBody(required = false) Map<String, Object> body) {
        try {
            financeFundsService.updateRecharge(body == null ? Map.of() : body);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserRechargeOrder::del */
    @RequiresPermissions("shop:userRechargeOrder:remove")
    @Log(title = "充值申请-del", businessType = BusinessType.DELETE)
    @PostMapping("/userRechargeOrder/del")
    public R<Boolean> rechargeDel(@RequestParam(required = false) Integer id) {
        try {
            financeFundsService.deleteRecharge(id);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 对齐 UserRechargeOrder::batch（仅 type=del） */
    @RequiresPermissions("shop:userRechargeOrder:remove")
    @Log(title = "充值申请-batch", businessType = BusinessType.DELETE)
    @PostMapping("/userRechargeOrder/batch")
    public R<Boolean> rechargeBatch(@RequestParam(required = false) List<Integer> ids,
                                    @RequestParam(required = false, defaultValue = "del") String type) {
        try {
            financeFundsService.batchDeleteRecharge(ids, type);
            return R.ok(true);
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        }
    }

    // ==================== 辅助 ====================

    private static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private static Integer parseInt(String s, Integer def) {
        if (s == null || s.trim().isEmpty()) return def;
        try {
            return Integer.valueOf(s.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private static int safePage(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    private static int safeSize(Integer size) {
        return size == null || size < 1 ? 15 : size;
    }
}
