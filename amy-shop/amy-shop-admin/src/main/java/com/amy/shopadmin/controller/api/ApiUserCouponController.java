package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.Coupon;
import com.amy.shopadmin.domain.entity.Order;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserCoupon;
import com.amy.shopadmin.mapper.CouponMapper;
import com.amy.shopadmin.mapper.OrderMapper;
import com.amy.shopadmin.mapper.UserCouponMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 前台会员优惠券（uniapp）：对齐原版 api/user/coupon/*。
 *
 * <p>实现基准：php/app/api/controller/user/Coupon.php、
 * php/app/service/admin/promotion/CouponService.php、
 * php/app/service/admin/user/UserCouponService.php、
 * php/app/model/user/UserCoupon.php。响应由 ApiResponseAdvice 统一为 {code,message,data}。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/coupon")
public class ApiUserCouponController {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int THREE_DAYS = 3 * 86400;

    private static final Map<Integer, String> STATUS_NAME = Map.of(
            1, "即将过期", 2, "正常", 3, "未开始", 4, "已使用", 5, "已过期");

    private final ShopTokenService tokenService;
    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final UserMapper userMapper;
    private final OrderMapper orderMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }

    /** 可领取优惠券列表 /user/coupon/getList */
    @GetMapping("/getList")
    public R<Map<String, Object>> getList(@RequestHeader(value = "Authorization", required = false) String auth,
                                          @RequestParam(required = false, defaultValue = "1") Integer page,
                                          @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        int now = (int) Instant.now().getEpochSecond();
        List<Coupon> rows = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getIsDelete, 0)
                .eq(Coupon::getIsShow, 1)
                .and(w -> w
                        .and(inner -> inner.le(Coupon::getUseStartDate, now).ge(Coupon::getUseEndDate, now))
                        .or().eq(Coupon::getSendType, 0))
                .orderByDesc(Coupon::getAddTime)
                .orderByDesc(Coupon::getCouponId));
        List<Map<String, Object>> all = new ArrayList<>(rows.size());
        for (Coupon coupon : rows) {
            Map<String, Object> item = couponPayload(coupon);
            int receiveNum = userId == null ? 0 : countUserCoupon(coupon.getCouponId(), userId);
            item.put("receiveNum", receiveNum);
            // 原版 Coupon.getIsReceiveAttr：limit_num > 0 且未达上限时 is_receive=1
            item.put("isReceive", userId != null && nvl(coupon.getLimitNum()) > 0
                    && receiveNum < coupon.getLimitNum() ? 1 : 0);
            all.add(item);
        }
        // 原版 receive_flag=1：按领取状态升序（未领取优先）
        all.sort(Comparator.comparingInt(m -> (Integer) m.get("isReceive")));
        int total = all.size();
        int from = Math.max(0, (page == null ? 1 : page - 1) * (size == null ? 15 : size));
        int to = Math.min(total, from + (size == null ? 15 : size));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", from >= total ? List.of() : all.subList(from, to));
        result.put("total", total);
        return R.ok(result);
    }

    /** 我的优惠券列表 /user/coupon/list */
    @GetMapping("/list")
    public R<Map<String, Object>> myList(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam(required = false, defaultValue = "1") Integer page,
                                         @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        int now = (int) Instant.now().getEpochSecond();
        List<UserCoupon> rows = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .orderByAsc(UserCoupon::getStartDate));
        Map<Integer, Coupon> couponById = new LinkedHashMap<>();
        List<Map<String, Object>> all = new ArrayList<>(rows.size());
        for (UserCoupon uc : rows) {
            Coupon coupon = couponById.computeIfAbsent(nvl(uc.getCouponId()), id -> couponMapper.selectById(id));
            all.add(userCouponPayload(uc, coupon, now));
        }
        // 原版 UserCouponService::getFilterResult：按状态升序
        all.sort(Comparator.comparingInt(m -> (Integer) m.get("status")));
        int total = all.size();
        int from = Math.max(0, (page == null ? 1 : page - 1) * (size == null ? 15 : size));
        int to = Math.min(total, from + (size == null ? 15 : size));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("records", from >= total ? List.of() : all.subList(from, to));
        result.put("total", total);
        return R.ok(result);
    }

    /** 领取优惠券 /user/coupon/claim */
    @PostMapping("/claim")
    public R<Object> claim(@RequestHeader(value = "Authorization", required = false) String auth,
                           @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer couponId = intValue(body == null ? null : body.getOrDefault("couponId", body.get("coupon_id")));
        if (couponId == null || couponId <= 0) return R.fail("优惠券不存在");
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || nvl(coupon.getIsDelete()) == 1) return R.fail("优惠券不存在");

        int userCouponCount = countUserCoupon(couponId, userId);
        if (nvl(coupon.getLimitNum()) > 0 && userCouponCount >= coupon.getLimitNum()) {
            return R.fail("已超出领取数量限制");
        }
        Long totalSent = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getCouponId, couponId));
        if (nvl(coupon.getSendNum()) > 0 && totalSent != null && totalSent >= coupon.getSendNum()) {
            return R.fail("已超出发放数量限制");
        }
        int isNewUser = nvl(coupon.getIsNewUser());
        if (isNewUser == 1) {
            if (userCouponCount > 0) return R.fail("该优惠券仅能领取一次");
            Long paidOrders = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                    .eq(Order::getUserId, userId)
                    .gt(Order::getPayStatus, 0));
            if (paidOrders != null && paidOrders > 0) return R.fail("该优惠券仅限新人领取");
        } else if (isNewUser == 2) {
            User user = userMapper.selectById(userId);
            List<Object> ranks = parseArray(coupon.getLimitUserRank());
            if (user == null || user.getRankId() == null || !ranks.contains(user.getRankId())) {
                return R.fail("您的会员等级无法领取该优惠券");
            }
        }

        int now = (int) Instant.now().getEpochSecond();
        int startDate;
        int endDate;
        if (nvl(coupon.getSendType()) == 1) {
            startDate = nvl(coupon.getUseStartDate());
            endDate = nvl(coupon.getUseEndDate());
        } else {
            startDate = now + nvl(coupon.getDelayDay()) * 86400;
            endDate = startDate + nvl(coupon.getUseDay()) * 86400;
        }
        UserCoupon uc = new UserCoupon();
        uc.setCouponId(couponId);
        uc.setUserId(userId);
        uc.setStartDate(startDate);
        uc.setEndDate(endDate);
        userCouponMapper.insert(uc);
        return R.ok(Boolean.TRUE);
    }

    /** 删除我的优惠券 /user/coupon/del */
    @PostMapping("/del")
    public R<Object> del(@RequestHeader(value = "Authorization", required = false) String auth,
                         @RequestParam(required = false) Integer id,
                         @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer couponUserId = id != null ? id
                : intValue(body == null ? null : body.getOrDefault("id", body.get("couponUserId")));
        if (couponUserId == null || couponUserId <= 0) return R.fail("#id错误");
        int rows = userCouponMapper.delete(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getId, couponUserId)
                .eq(UserCoupon::getUserId, userId));
        return rows > 0 ? R.ok(Boolean.TRUE) : R.fail("删除失败");
    }

    /** 优惠券详情 /user/coupon/detail */
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestParam(required = false) Integer id) {
        Integer userId = uid(auth);
        Coupon coupon = id == null ? null : couponMapper.selectById(id);
        if (coupon == null) return R.fail("优惠券不存在");
        Map<String, Object> item = couponPayload(coupon);
        int receiveNum = userId == null ? 0 : countUserCoupon(coupon.getCouponId(), userId);
        item.put("receiveNum", receiveNum);
        item.put("isReceive", userId != null && nvl(coupon.getLimitNum()) > 0
                && receiveNum < coupon.getLimitNum() ? 1 : 0);
        return R.ok(item);
    }

    private int countUserCoupon(Integer couponId, Integer userId) {
        Long count = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getCouponId, couponId)
                .eq(UserCoupon::getUserId, userId));
        return count == null ? 0 : count.intValue();
    }

    /** 对齐 php/app/model/user/UserCoupon.php 的 status/status_name/时间格式与关联字段 */
    private Map<String, Object> userCouponPayload(UserCoupon uc, Coupon coupon, int now) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", uc.getId());
        item.put("couponId", uc.getCouponId());
        item.put("couponSn", nvl(uc.getCouponSn()));
        item.put("userId", uc.getUserId());
        item.put("usedTime", nvl(uc.getUsedTime()));
        item.put("orderId", nvl(uc.getOrderId()));
        item.put("startDate", formatTime(uc.getStartDate()));
        item.put("endDate", formatTime(uc.getEndDate()));
        int status;
        if (nvl(uc.getOrderId()) > 0) {
            status = 4;
        } else if (nvl(uc.getEndDate()) < now) {
            status = 5;
        } else if (nvl(uc.getStartDate()) < now - THREE_DAYS && nvl(uc.getEndDate()) - THREE_DAYS < now) {
            status = 1;
        } else if (nvl(uc.getStartDate()) > now) {
            status = 3;
        } else {
            status = 2;
        }
        item.put("status", status);
        item.put("statusName", STATUS_NAME.get(status));
        if (coupon != null) {
            item.put("couponName", coupon.getCouponName());
            item.put("shopId", coupon.getShopId());
            item.put("minOrderAmount", coupon.getMinOrderAmount());
            item.put("sendRangeData", parseArray(coupon.getSendRangeData()));
            item.put("couponMoney", formatAmount(coupon.getCouponMoney()));
            item.put("couponType", coupon.getCouponType());
            item.put("couponDiscount", formatAmount(coupon.getCouponDiscount()));
            item.put("isGlobal", coupon.getIsGlobal());
            item.put("couponDesc", coupon.getCouponDesc());
        }
        return item;
    }

    /** 与 ApiHomeController#couponPayload 保持同一套出参 */
    private Map<String, Object> couponPayload(Coupon coupon) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("couponId", coupon.getCouponId());
        item.put("couponName", coupon.getCouponName());
        item.put("couponMoney", formatAmount(coupon.getCouponMoney()));
        item.put("couponDiscount", formatAmount(coupon.getCouponDiscount()));
        item.put("couponDesc", coupon.getCouponDesc());
        item.put("couponType", coupon.getCouponType());
        item.put("sendRange", coupon.getSendRange());
        item.put("sendRangeData", parseArray(coupon.getSendRangeData()));
        item.put("minOrderAmount", coupon.getMinOrderAmount());
        item.put("sendStartDate", formatTime(coupon.getSendStartDate()));
        item.put("sendEndDate", formatTime(coupon.getSendEndDate()));
        item.put("sendType", coupon.getSendType());
        item.put("useDay", coupon.getUseDay());
        item.put("useStartDate", formatTime(coupon.getUseStartDate()));
        item.put("useEndDate", formatTime(coupon.getUseEndDate()));
        item.put("isShow", coupon.getIsShow());
        item.put("isGlobal", coupon.getIsGlobal());
        item.put("isNewUser", coupon.getIsNewUser());
        item.put("enabledClickGet", coupon.getEnabledClickGet());
        item.put("limitUserRank", parseArray(coupon.getLimitUserRank()));
        item.put("shopId", coupon.getShopId());
        item.put("isDelete", coupon.getIsDelete());
        item.put("limitNum", coupon.getLimitNum());
        item.put("delayDay", coupon.getDelayDay());
        item.put("sendNum", coupon.getSendNum());
        item.put("maxOrderAmount", coupon.getMaxOrderAmount());
        item.put("couponUnit", coupon.getCouponUnit());
        item.put("reduceType", coupon.getReduceType());
        item.put("addTime", formatTime(coupon.getAddTime()));
        item.put("isReceive", 0);
        item.put("receiveNum", 0);
        return item;
    }

    private List<Object> parseArray(String raw) {
        if (raw == null || raw.trim().isEmpty()) return new ArrayList<>();
        try {
            return objectMapper.readValue(raw, new TypeReference<List<Object>>() {});
        } catch (Exception ignored) {
            return new ArrayList<>();
        }
    }

    private static String formatTime(Integer timestamp) {
        if (timestamp == null || timestamp <= 0) return "";
        return Instant.ofEpochSecond(timestamp).atZone(ZONE).format(TIME_FMT);
    }

    private static String formatAmount(BigDecimal value) {
        if (value == null) return "0";
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() <= 0) return stripped.toBigInteger().toString();
        return stripped.toPlainString();
    }

    private static Integer intValue(Object value) {
        if (value == null) return null;
        try {
            return Integer.valueOf(value.toString().trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int nvl(Integer value) {
        return Objects.requireNonNullElse(value, 0);
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }
}
