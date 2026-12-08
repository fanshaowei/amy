package com.amy.sunpalaceartspace.controller;

import com.amy.common.core.domain.R;
import com.amy.common.core.utils.poi.ExcelUtil;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.sunpalaceartspace.domain.entity.ReservationOrder;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderManualReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderReq;
import com.amy.sunpalaceartspace.domain.req.ReservationOrderUpdateStatusReq;
import com.amy.sunpalaceartspace.domain.resp.OrderVerifyCodeResp;
import com.amy.sunpalaceartspace.domain.vo.ReservationOrderVO;
import com.amy.sunpalaceartspace.service.IProjectsService;
import com.amy.sunpalaceartspace.service.IReservationOrderService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 预约订单 信息操作处理（MyBatis-Plus 模式）
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Slf4j
@RestController
@RequestMapping("/reservation/order")
public class ReservationOrderController extends BaseController {

    @Autowired
    private IReservationOrderService reservationOrderService;

    @Autowired
    private IProjectsService projectsService;

    /**
     * 查询预约订单列表（MP IPage 分页）
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(ReservationOrderReq req) {
        PageDomain pageDomain = TableSupport.buildPageRequest();
        Page<ReservationOrderVO> page = new Page<>(pageDomain.getPageNum(), pageDomain.getPageSize());
        IPage<ReservationOrderVO> result = reservationOrderService.selectReservationOrderList(page, req);
        return R.ok(new TableDataInfo(result.getRecords(), (int) result.getTotal()));
    }

    /**
     * 预约总人数（预约人本人 + 随行，按 guests_num 求和）
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:list")
    @GetMapping("/user-count")
    public R<Long> userCount() {
        return R.ok(reservationOrderService.selectReservationUserCount());
    }

    /**
     * 导出预约订单列表
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:export")
    @Log(title = "预约订单管理", businessType = BusinessType.EXPORT)
    @PostMapping("/export")
    public void export(HttpServletResponse response, @RequestBody ReservationOrderReq req) {
        List<ReservationOrderVO> list = reservationOrderService.selectReservationOrderExportList(req);
        ExcelUtil<ReservationOrderVO> util = new ExcelUtil<>(ReservationOrderVO.class);
        util.exportExcel(response, list, "预约订单数据");
    }

    /**
     * 获取预约订单详细信息
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:query")
    @GetMapping(value = "/{reservationOrderId}")
    public R<ReservationOrderVO> getInfo(@PathVariable("reservationOrderId") Long reservationOrderId) {
        return R.ok(reservationOrderService.selectReservationOrderById(reservationOrderId));
    }

    /**
     * 后台手动添加预约订单（线下 / 电话补录）
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:add")
    @Log(title = "手动创建预约订单", businessType = BusinessType.INSERT)
    @PostMapping("/manual/generate")
    public R<ReservationOrder> manualGenerateOrder(@Validated @RequestBody ReservationOrderManualReq req) {
        return R.ok(reservationOrderService.manualGenerateOrder(req));
    }

    /**
     * 修改预约订单
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:edit")
    @Log(title = "预约订单管理", businessType = BusinessType.UPDATE)
    @PutMapping
    public R<Boolean> edit(@Validated @RequestBody ReservationOrderReq req) {
        return R.ok(reservationOrderService.updateReservationOrder(req));
    }

    /**
     * 删除预约订单（软删除：ReservationOrder 继承 BaseEntity 且 del_flag 标注 @TableLogic，
     * MP 的 removeByIds 会转换为 UPDATE ... SET del_flag='1'，物理行不会被移除）
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:remove")
    @Log(title = "预约订单管理", businessType = BusinessType.DELETE)
    @DeleteMapping("/{reservationOrderIds}")
    public R<Boolean> remove(@PathVariable Long[] reservationOrderIds) {
        return R.ok(reservationOrderService.removeReservationOrderByIds(reservationOrderIds));
    }

    /**
     * 后台取消预约订单（仅「待核销」状态可取消，业务校验在 Service 层）
     */
    @RequiresPermissions("sunpalaceartspace:reservationOrder:cancel")
    @Log(title = "预约订单管理-取消预约", businessType = BusinessType.UPDATE)
    @PutMapping("/cancel/{reservationOrderId}")
    public R<Boolean> cancel(@PathVariable("reservationOrderId") Long reservationOrderId) {
        return R.ok(reservationOrderService.cancelReservationOrder(reservationOrderId));
    }

    @RequiresPermissions("sunpalaceartspace:reservationOrder:edit")
    @Log(title = "订单管理-更新状态", businessType = BusinessType.UPDATE)
    @PutMapping("/update/status")
    public void updateOrderStatus(@RequestBody ReservationOrderUpdateStatusReq req){
        reservationOrderService.updateReservationOrderStatus(req.getOrderId(), req.getStatus(), req.getStatus().getName());
    }

    /**
     * 管理后台获取核销码（二维码弹窗每次打开 / 倒计时归零时调用）。
     * <p>返回一枚「新」核销码，并同时返回这枚码的有效时长（分钟）——时长随码下发，
     * 前端倒计时与后端 Redis TTL 严格对齐；列表接口不返回任何核销码字段。</p>
     * <p>小程序预约订单与手动添加订单走同一逻辑：打开二维码入口即换发新码。
     * 手动订单核销端不校验 Redis 码，写缓存只影响后台展示与倒计时。</p>
     */
    @GetMapping("/verify-code/{reservationNum}")
    public R<OrderVerifyCodeResp> getOrderVerifyCode(@PathVariable("reservationNum") String reservationNum) {
        return R.ok(reservationOrderService.refreshReservationVerifyCode(reservationNum));
    }
}
