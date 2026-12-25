package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.amy.shopadmin.service.ShopOrderViewService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/**
 * 前台会员中心 - 积分/收藏/站内信/留言/发票/企业认证/签到（对齐 Tigshop api/user/*）。
 */
@RequiredArgsConstructor
@RestController
public class ApiUserMiscController {

    private final ShopTokenService tokenService;
    private final UserMapper userMapper;
    private final UserPointsLogMapper userPointsLogMapper;
    private final UserMessageMapper userMessageMapper;
    private final FeedbackMapper feedbackMapper;
    private final CollectProductMapper collectProductMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final UserInvoiceMapper userInvoiceMapper;
    private final OrderInvoiceMapper orderInvoiceMapper;
    private final OrderMapper orderMapper;
    private final UserCompanyMapper userCompanyMapper;
    private final SignMapper signMapper;
    private final com.amy.shopadmin.mapper.UserBalanceLogMapper balanceLogMapper;

    private Integer uid(String auth) { return tokenService.getUserIdFromHeader(auth); }

    // ===== 账户明细 user/account/list =====
    @GetMapping("/api/user/account/list")
    public R<Map<String, Object>> accountList(@RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestParam(required = false, defaultValue = "1") Integer page,
                                              @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Page<UserBalanceLog> pg = new Page<>(page, size);
        Page<UserBalanceLog> res = balanceLogMapper.selectPage(pg, Wrappers.<com.amy.shopadmin.domain.entity.UserBalanceLog>lambdaQuery()
                        .eq(UserBalanceLog::getUserId, userId)
                        .orderByDesc(UserBalanceLog::getChangeTime));
        // 对齐 PHP UserBalanceLog 模型：append change_type_name、change_time 格式化为 yyyy-MM-dd HH:mm:ss
        List<Map<String, Object>> records = new ArrayList<>();
        Map<Integer, String> changeTypeName = Map.of(1, "增加", 2, "减少", 99, "其他");
        for (UserBalanceLog log : res.getRecords()) {
            records.add(mapOf(
                    "log_id", log.getLogId(),
                    "change_type", log.getChangeType(),
                    "change_type_name", changeTypeName.getOrDefault(log.getChangeType(), ""),
                    "change_time", ShopOrderViewService.formatTime(log.getChangeTime()),
                    "change_desc", log.getChangeDesc() == null ? "" : log.getChangeDesc(),
                    "balance", log.getBalance(),
                    "frozen_balance", log.getFrozenBalance(),
                    "after_balance", log.getAfterBalance()));
        }
        return R.ok(mapOf("records", records, "total", res.getTotal()));
    }

    // ===== 积分日志 user/pointsLog/list =====
    @GetMapping("/api/user/pointsLog/list")
    public R<Map<String, Object>> pointsLog(@RequestHeader(value = "Authorization", required = false) String auth,
                                            @RequestParam(required = false, defaultValue = "1") Integer page,
                                            @RequestParam(required = false, defaultValue = "15") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Page<UserPointsLog> pg = new Page<>(page, size);
        Page<UserPointsLog> res = userPointsLogMapper.selectPage(pg, Wrappers.<UserPointsLog>lambdaQuery()
                .eq(UserPointsLog::getUserId, userId).orderByDesc(UserPointsLog::getChangeTime));
        User u = userMapper.selectById(userId);
        return R.ok(mapOf("records", res.getRecords(), "total", res.getTotal(),
                "user_points", u == null ? 0 : u.getPoints()));
    }

    // ===== 商品收藏 user/collectProduct/* =====
    @GetMapping("/api/user/collectProduct/list")
    public R<Map<String, Object>> collectList(@RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestParam(required = false, defaultValue = "1") Integer page,
                                              @RequestParam(required = false, defaultValue = "15") Integer size,
                                              @RequestParam(required = false) String keyword) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        // 对齐 PHP CollectProductService：仅返回商品未删除（is_delete=0）的收藏，支持商品名 keyword
        List<CollectProduct> all = collectProductMapper.selectList(Wrappers.<CollectProduct>lambdaQuery()
                .eq(CollectProduct::getUserId, userId).orderByDesc(CollectProduct::getCollectId));
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<Map<String, Object>> rows = new ArrayList<>();
        for (CollectProduct c : all) {
            Product p = c.getProductId() == null ? null : productMapper.selectById(c.getProductId());
            if (p == null || (p.getIsDelete() != null && p.getIsDelete() == 1)) continue;
            if (!kw.isEmpty() && (p.getProductName() == null || !p.getProductName().toLowerCase().contains(kw))) continue;
            rows.add(collectView(c, p));
        }
        int total = rows.size();
        int from = Math.max(0, (page - 1) * size);
        int to = Math.min(rows.size(), from + size);
        List<Map<String, Object>> records = from >= rows.size() ? List.of() : rows.subList(from, to);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("records", records);
        data.put("total", total);
        return R.ok(data);
    }

    /** 收藏单项：收藏记录 + 商品绑定字段（对齐 PHP CollectProduct::product() bind），price 取 SKU 最低价 */
    private Map<String, Object> collectView(CollectProduct c, Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("collectId", c.getCollectId());
        m.put("userId", c.getUserId());
        m.put("productId", c.getProductId());
        m.put("addTime", c.getAddTime());
        m.put("productName", p.getProductName());
        m.put("productSn", p.getProductSn());
        m.put("picThumb", p.getPicThumb());
        m.put("picUrl", p.getPicUrl());
        m.put("productPrice", p.getProductPrice());
        m.put("marketPrice", p.getMarketPrice());
        m.put("productStock", p.getProductStock());
        m.put("productType", p.getProductType());
        m.put("productStatus", p.getProductStatus());
        m.put("isPromote", p.getIsPromote());
        m.put("promotePrice", p.getPromotePrice());
        m.put("promoteStartDate", p.getPromoteStartDate());
        m.put("promoteEndDate", p.getPromoteEndDate());
        m.put("isAttention", 0);
        m.put("price", resolveProductPrice(p));
        return m;
    }

    /** 对齐 PHP CollectProductService：sku_min_price > 0 时用 SKU 最低价，否则商品价 */
    private java.math.BigDecimal resolveProductPrice(Product p) {
        if (p == null) return java.math.BigDecimal.ZERO;
        if (p.getProductId() != null) {
            List<ProductSku> skus = productSkuMapper.selectList(Wrappers.<ProductSku>lambdaQuery()
                    .eq(ProductSku::getProductId, p.getProductId()));
            java.math.BigDecimal min = null;
            for (ProductSku s : skus) {
                if (s.getSkuPrice() != null && s.getSkuPrice().signum() > 0
                        && (min == null || s.getSkuPrice().compareTo(min) < 0)) min = s.getSkuPrice();
            }
            if (min != null) return min;
        }
        return p.getProductPrice() == null ? java.math.BigDecimal.ZERO : p.getProductPrice();
    }

    @PostMapping("/api/user/collectProduct/save")
    public R<Boolean> collectSave(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer productId = intVal(body == null ? null : body.get("product_id"));
        if (productId == null) productId = intVal(body == null ? null : body.get("productId"));
        if (productId == null || productId <= 0) return R.fail("商品参数错误");
        Product product = productMapper.selectById(productId);
        if (product == null || (product.getIsDelete() != null && product.getIsDelete() == 1)) {
            return R.fail("该商品不存在");
        }
        long exists = collectProductMapper.selectCount(Wrappers.<CollectProduct>lambdaQuery()
                .eq(CollectProduct::getUserId, userId).eq(CollectProduct::getProductId, productId));
        if (exists > 0) return R.fail("该商品已经存在于您的收藏夹中");
        CollectProduct c = new CollectProduct();
        c.setUserId(userId);
        c.setProductId(productId);
        c.setAddTime(now());
        return R.ok(collectProductMapper.insert(c) > 0);
    }

    /** 取消收藏：对齐 PHP CollectProductService::deleteCollect —— 前端传的是 product_id，不是 collect_id */
    @PostMapping("/api/user/collectProduct/cancel")
    public R<Boolean> collectCancel(@RequestHeader(value = "Authorization", required = false) String auth,
                                    @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer id = intVal(body == null ? null : body.get("id"));
        if (id == null) id = intVal(body == null ? null : body.get("product_id"));
        if (id == null || id <= 0) return R.fail("该收藏不存在");
        CollectProduct c = collectProductMapper.selectOne(Wrappers.<CollectProduct>lambdaQuery()
                .eq(CollectProduct::getUserId, userId).eq(CollectProduct::getProductId, id).last("limit 1"));
        if (c == null) return R.fail("该收藏不存在");
        return R.ok(collectProductMapper.deleteById(c.getCollectId()) > 0);
    }

    // ===== 站内信 user/message/* =====
    @GetMapping("/api/user/message/list")
    public R<Map<String, Object>> messageList(@RequestHeader(value = "Authorization", required = false) String auth,
                                              @RequestParam(required = false, defaultValue = "1") Integer page,
                                              @RequestParam(required = false, defaultValue = "15") Integer size,
                                              @RequestParam(required = false, defaultValue = "0") Integer unread) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        QueryWrapper<UserMessage> qw = new QueryWrapper<>();
        qw.eq("user_id", userId);
        if (unread != null && unread == 1) qw.eq("is_read", 0);
        qw.orderByDesc("add_time");
        Page<UserMessage> pg = new Page<>(page, size);
        Page<UserMessage> res = userMessageMapper.selectPage(pg, qw);
        return R.ok(mapOf("records", res.getRecords(), "total", res.getTotal()));
    }

    @PostMapping("/api/user/message/updateAllRead")
    public R<Boolean> messageAllRead(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        UserMessage upd = new UserMessage();
        upd.setIsRead(1);
        return R.ok(userMessageMapper.update(upd, Wrappers.<UserMessage>lambdaUpdate()
                .eq(UserMessage::getUserId, userId)) > 0);
    }

    @PostMapping("/api/user/message/updateMessageRead")
    public R<Boolean> messageRead(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer id = intVal(body.get("id"));
        if (id == null) return R.fail("参数错误");
        UserMessage m = userMessageMapper.selectById(id);
        if (m == null || !Objects.equals(m.getUserId(), userId)) return R.fail("站内信不存在");
        UserMessage upd = new UserMessage();
        upd.setMessageId(id);
        upd.setIsRead(1);
        return R.ok(userMessageMapper.updateById(upd) > 0);
    }

    @PostMapping("/api/user/message/del")
    public R<Boolean> messageDel(@RequestHeader(value = "Authorization", required = false) String auth,
                                 @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Integer id = intVal(body.get("id"));
        UserMessage m = id == null ? null : userMessageMapper.selectById(id);
        if (m == null || !Objects.equals(m.getUserId(), userId)) return R.fail("站内信不存在");
        return R.ok(userMessageMapper.deleteById(id) > 0);
    }

    // ===== 留言反馈 user/feedback/* =====
    @GetMapping("/api/user/feedback/list")
    public R<Map<String, Object>> feedbackList(@RequestHeader(value = "Authorization", required = false) String auth,
                                               @RequestParam(required = false, defaultValue = "1") Integer page,
                                               @RequestParam(required = false, defaultValue = "15") Integer size,
                                               @RequestParam(required = false, defaultValue = "-1") Integer isOrder,
                                               @RequestParam(required = false) Integer productId,
                                               @RequestParam(required = false) Integer orderId,
                                               @RequestParam(required = false) Integer type,
                                               @RequestParam(required = false) Integer status,
                                               @RequestParam(required = false) Integer sort) {
        Integer userId = uid(auth);
        QueryWrapper<Feedback> qw = new QueryWrapper<>();
        // 对齐 PHP FeedbackService::filterQuery：登录会员只看自己的，游客可按商品查看（用于商品咨询）
        if (userId != null) qw.eq("user_id", userId);
        if (productId != null && productId > 0) qw.eq("product_id", productId);
        if (orderId != null && orderId > 0) qw.eq("order_id", orderId);
        if (isOrder != null && isOrder != -1) {
            if (isOrder == 1) qw.eq("order_id", 0); else qw.gt("order_id", 0);
        }
        if (type != null && type >= 0) qw.eq("type", type);
        if (status != null && status > -1) qw.eq("status", status);
        qw.eq("parent_id", 0);
        qw.orderByDesc("id");
        Page<Feedback> pg = new Page<>(page, size);
        Page<Feedback> res = feedbackMapper.selectPage(pg, qw);
        List<Map<String, Object>> records = new ArrayList<>();
        for (Feedback f : res.getRecords()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", f.getId());
            m.put("parentId", f.getParentId());
            m.put("userId", f.getUserId());
            m.put("username", f.getUsername());
            m.put("email", f.getEmail());
            m.put("mobile", f.getMobile());
            m.put("title", f.getTitle());
            m.put("type", f.getType());
            m.put("typeName", feedbackTypeName(f.getType()));
            m.put("status", f.getStatus());
            m.put("statusName", feedbackStatusName(f.getStatus()));
            m.put("content", f.getContent());
            m.put("addTime", ShopOrderViewService.formatTime(f.getAddTime()));
            m.put("feedbackPics", ShopOrderViewService.parseJsonArray(f.getFeedbackPics()));
            m.put("productId", f.getProductId());
            m.put("orderId", f.getOrderId());
            m.put("shopId", f.getShopId());
            m.put("complaintInfo", f.getComplaintInfo());
            if (f.getId() != null) {
                Feedback reply = feedbackMapper.selectOne(Wrappers.<Feedback>lambdaQuery()
                        .eq(Feedback::getParentId, f.getId())
                        .orderByDesc(Feedback::getId).last("limit 1"));
                if (reply != null) {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("id", reply.getId());
                    r.put("parentId", reply.getParentId());
                    r.put("username", reply.getUsername());
                    r.put("content", reply.getContent());
                    r.put("addTime", ShopOrderViewService.formatTime(reply.getAddTime()));
                    m.put("reply", r);
                } else {
                    m.put("reply", null);
                }
            }
            records.add(m);
        }
        return R.ok(mapOf("records", records, "total", res.getTotal()));
    }

    private static String feedbackTypeName(Integer type) {
        if (type == null) return "";
        return switch (type) {
            case 0 -> "建议";
            case 1 -> "投诉";
            case 2 -> "商品";
            case 3 -> "其他";
            case 4 -> "店铺投诉";
            case 5 -> "订单问题";
            case 6 -> "订单咨询";
            default -> "";
        };
    }

    private static String feedbackStatusName(Integer status) {
        if (status == null) return "";
        return switch (status) {
            case 0 -> "待回复";
            case 1 -> "已回复";
            case 2 -> "无效";
            default -> "";
        };
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#039;");
    }

    @PostMapping("/api/user/feedback/submit")
    public R<Object> feedbackSubmit(@RequestHeader(value = "Authorization", required = false) String auth,
                                    @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String content = str(body.get("content"));
        if (content == null || content.isEmpty()) return R.fail("留言内容不能为空");
        User u = userMapper.selectById(userId);
        if (u == null) return R.fail("用户不存在");
        Feedback f = new Feedback();
        f.setUserId(userId);
        f.setUsername(u.getUsername());
        f.setEmail(str(body.get("email")));
        f.setMobile(str(body.get("mobile")));
        String title = str(body.get("title"));
        f.setTitle(title == null ? "" : escapeHtml(title));
        f.setType(intVal(body.get("type")) == null ? 0 : intVal(body.get("type")));
        f.setContent(escapeHtml(content));
        f.setProductId(firstInt(body, "product_id", "productId"));
        f.setOrderId(firstInt(body, "order_id", "orderId"));
        f.setShopId(firstInt(body, "shop_id", "shopId"));
        f.setComplaintInfo(str(body.getOrDefault("complaint_info", body.get("complaintInfo"))));
        f.setParentId(0);
        f.setStatus(0);
        Object pics = body.containsKey("feedback_pics") ? body.get("feedback_pics") : body.get("feedbackPics");
        f.setFeedbackPics(pics == null ? "" : toJson(pics));
        f.setAddTime(now());
        Long id = feedbackMapper.insert(f) > 0 ? f.getId().longValue() : null;
        return id == null ? R.fail("未知错误,提交失败") : R.ok(id);
    }

    // ===== 增票资质 user/invoice/* =====
    /** 增票资质详情：未申请返回 {status:0}（对齐 PHP UserInvoiceService::getUserInvoiceDetail） */
    @GetMapping("/api/user/invoice/detail")
    public R<Object> invoiceDetail(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        UserInvoice inv = userInvoiceMapper.selectOne(Wrappers.<UserInvoice>lambdaQuery()
                .eq(UserInvoice::getUserId, userId).orderByDesc(UserInvoice::getInvoiceId).last("limit 1"));
        if (inv == null) return R.ok(mapOf("status", 0));
        return R.ok(inv);
    }

    /** 增票资质审核状态：仅 status=1（审核通过）返回对象，否则 false */
    @GetMapping("/api/user/invoice/getStatus")
    public R<Object> invoiceStatus(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        UserInvoice inv = userInvoiceMapper.selectOne(Wrappers.<UserInvoice>lambdaQuery()
                .eq(UserInvoice::getUserId, userId).orderByDesc(UserInvoice::getInvoiceId).last("limit 1"));
        if (inv != null && inv.getStatus() != null && inv.getStatus() == 1) return R.ok(inv);
        return R.ok(Boolean.FALSE);
    }

    /** 新增增票资质：已申请过则拒绝（对齐 PHP UserInvoiceService::createUserInvoice） */
    @PostMapping("/api/user/invoice/create")
    public R<Boolean> invoiceCreate(@RequestHeader(value = "Authorization", required = false) String auth,
                                    @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            Map<String, Object> data = invoiceCommonData(body);
            Long exist = userInvoiceMapper.selectCount(Wrappers.<UserInvoice>lambdaQuery()
                    .eq(UserInvoice::getUserId, userId));
            if (exist != null && exist > 0) {
                throw new IllegalStateException("您已申请过增值税专用发票开票资质，请勿重复申请");
            }
            UserInvoice inv = new UserInvoice();
            inv.setUserId(userId);
            inv.setStatus(intVal(data.get("status")));
            inv.setTitleType(intVal(data.get("titleType")));
            inv.setCompanyName(str(data.get("companyName")));
            inv.setCompanyCode(str(data.get("companyCode")));
            inv.setCompanyAddress(str(data.get("companyAddress")));
            inv.setCompanyPhone(str(data.get("companyPhone")));
            inv.setCompanyBank(str(data.get("companyBank")));
            inv.setCompanyAccount(str(data.get("companyAccount")));
            inv.setAddTime(now());
            return R.ok(userInvoiceMapper.insert(inv) > 0);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /** 修改增票资质（对齐 PHP UserInvoiceService::updateUserInvoice） */
    @PostMapping("/api/user/invoice/update")
    public R<Boolean> invoiceUpdate(@RequestHeader(value = "Authorization", required = false) String auth,
                                    @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        try {
            Integer id = firstIntOf(body, "id", "invoiceId", "invoice_id");
            if (id == null || id <= 0) throw new IllegalStateException("#id错误");
            Map<String, Object> data = invoiceCommonData(body);
            UserInvoice exist = userInvoiceMapper.selectOne(Wrappers.<UserInvoice>lambdaQuery()
                    .eq(UserInvoice::getInvoiceId, id).eq(UserInvoice::getUserId, userId).last("limit 1"));
            if (exist == null) throw new IllegalStateException("增票资质不存在");
            UserInvoice upd = new UserInvoice();
            upd.setInvoiceId(id);
            upd.setUserId(userId);
            upd.setStatus(intVal(data.get("status")));
            upd.setTitleType(intVal(data.get("titleType")));
            upd.setCompanyName(str(data.get("companyName")));
            upd.setCompanyCode(str(data.get("companyCode")));
            upd.setCompanyAddress(str(data.get("companyAddress")));
            upd.setCompanyPhone(str(data.get("companyPhone")));
            upd.setCompanyBank(str(data.get("companyBank")));
            upd.setCompanyAccount(str(data.get("companyAccount")));
            return R.ok(userInvoiceMapper.updateById(upd) > 0);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    /**
     * 增票资质公共校验/字段规整（对齐 UserInvoiceService::getCommonData）：
     * companyName 必填 ≤100；isConfirm 必须为 1；invoiceType 非 0 → status=2，否则 0。
     */
    private Map<String, Object> invoiceCommonData(Map<String, Object> body) {
        Map<String, Object> b = body == null ? new HashMap<>() : body;
        String companyName = strOr(b, "", "companyName", "company_name");
        if (companyName.isEmpty()) throw new IllegalStateException("增票资质申请名称不能为空");
        if (companyName.length() > 100) throw new IllegalStateException("增票资质申请名称最多100个字符");
        int isConfirm = intValOr(b, 0, "isConfirm", "is_confirm");
        if (isConfirm != 1) throw new IllegalStateException("请勾选已阅读并同意《增票资质确认书》");
        int invoiceType = intValOr(b, 1, "invoiceType", "invoice_type");
        int titleType = intValOr(b, 2, "titleType", "title_type");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", invoiceType != 0 ? 2 : 0);
        data.put("titleType", titleType);
        data.put("companyName", companyName);
        data.put("companyCode", strOr(b, "", "companyCode", "company_code"));
        data.put("companyAddress", strOr(b, "", "companyAddress", "company_address"));
        data.put("companyPhone", strOr(b, "", "companyPhone", "company_phone"));
        data.put("companyBank", strOr(b, "", "companyBank", "company_bank"));
        data.put("companyAccount", strOr(b, "", "companyAccount", "company_account"));
        return data;
    }

    // ===== 订单发票 user/orderInvoice/* =====
    /** 订单发票详情：按订单 id 查；无记录但订单 invoice_data 非空则生成并返回（对齐 OrderInvoiceService::getOrderInvoiceDetail） */
    @GetMapping("/api/user/orderInvoice/detail")
    public R<Object> orderInvoiceDetail(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @RequestParam(required = false) Integer id,
                                        @RequestParam(required = false) Integer orderId) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        int oid = id != null ? id : (orderId == null ? 0 : orderId);
        OrderInvoice inv = orderInvoiceMapper.selectOne(Wrappers.<OrderInvoice>lambdaQuery()
                .eq(OrderInvoice::getUserId, userId).eq(OrderInvoice::getOrderId, oid).last("limit 1"));
        if (inv == null && oid > 0) {
            Order order = orderMapper.selectById(oid);
            if (order != null && order.getInvoiceData() != null && !order.getInvoiceData().isBlank()) {
                Map<String, Object> data = parseJson(order.getInvoiceData());
                if (!data.isEmpty()) {
                    OrderInvoice created = new OrderInvoice();
                    created.setUserId(userId);
                    created.setOrderId(oid);
                    created.setInvoiceType(intValOr(data, 1, "invoice_type", "invoiceType"));
                    created.setTitleType(intValOr(data, 1, "title_type", "titleType"));
                    created.setCompanyName(strOfAny(data, "company_name", "companyName"));
                    created.setCompanyCode(strOfAny(data, "company_code", "companyCode"));
                    created.setCompanyAddress(strOfAny(data, "company_address", "companyAddress"));
                    created.setCompanyPhone(strOfAny(data, "company_phone", "companyPhone"));
                    created.setCompanyBank(strOfAny(data, "company_bank", "companyBank"));
                    created.setCompanyAccount(strOfAny(data, "company_account", "companyAccount"));
                    created.setInvoiceContent(strOfAny(data, "invoice_content", "invoiceContent"));
                    created.setAmount(new java.math.BigDecimal(strOr(data, "0.00", "amount", "amount")));
                    created.setMobile(strOfAny(data, "mobile", "mobile"));
                    created.setEmail(strOfAny(data, "email", "email"));
                    created.setStatus(0);
                    created.setAddTime(now());
                    orderInvoiceMapper.insert(created);
                }
            }
        }
        if (inv == null) return R.ok(null);
        return R.ok(inv);
    }

    @PostMapping("/api/user/orderInvoice/create")
    public R<Boolean> orderInvoiceCreate(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestBody(required = false) Map<String, Object> body) {
        return orderInvoiceSave(auth, body, true);
    }

    @PostMapping("/api/user/orderInvoice/update")
    public R<Boolean> orderInvoiceUpdate(@RequestHeader(value = "Authorization", required = false) String auth,
                                         @RequestBody(required = false) Map<String, Object> body) {
        return orderInvoiceSave(auth, body, false);
    }

    /**
     * 订单发票创建/更新（对齐 OrderInvoiceService::updateOrderInvoicePc）：
     * id 即订单号；amount 需满足金额格式；更新时校验存在且未通过审核；同步订单 invoice_data。
     */
    private R<Boolean> orderInvoiceSave(String auth, Map<String, Object> body, boolean isAdd) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Map<String, Object> b = body == null ? new HashMap<>() : body;
        try {
            Integer orderId = firstIntOf(b, "id", "orderId", "order_id");
            if (orderId == null || orderId <= 0) throw new IllegalStateException("#id错误");
            String amountStr = strOr(b, "0.00", "amount", "amount").trim();
            if (amountStr.isEmpty()) amountStr = "0.00";
            if (!amountStr.matches("^\\d{1,15}(\\.\\d{1,2})?$")) {
                throw new IllegalStateException("发票金额格式错误");
            }
            java.math.BigDecimal amount = new java.math.BigDecimal(amountStr);
            int invoiceType = intValOr(b, 1, "invoiceType", "invoice_type");
            int titleType = intValOr(b, 1, "titleType", "title_type");
            String companyName = strOr(b, "", "companyName", "company_name");
            String invoiceContent = strOr(b, "商品明细", "invoiceContent", "invoice_content");
            if (invoiceContent.isEmpty()) invoiceContent = "商品明细";
            String mobile = strOr(b, "", "mobile", "mobile");
            String email = strOr(b, "", "email", "email");
            String companyCode = strOr(b, "", "companyCode", "company_code");
            String companyAddress = strOr(b, "", "companyAddress", "company_address");
            String companyPhone = strOr(b, "", "companyPhone", "company_phone");
            String companyBank = strOr(b, "", "companyBank", "company_bank");
            String companyAccount = strOr(b, "", "companyAccount", "company_account");

            Order order = orderMapper.selectById(orderId);
            if (order == null) throw new IllegalStateException("订单不存在");

            if (isAdd) {
                OrderInvoice inv = new OrderInvoice();
                inv.setUserId(userId);
                inv.setOrderId(orderId);
                inv.setInvoiceType(invoiceType);
                inv.setTitleType(titleType);
                inv.setCompanyName(companyName);
                inv.setInvoiceContent(invoiceContent);
                inv.setAmount(amount);
                inv.setMobile(mobile);
                inv.setEmail(email);
                inv.setStatus(0);
                inv.setAddTime(now());
                if (titleType == 2) {
                    inv.setCompanyCode(companyCode);
                    inv.setCompanyAddress(companyAddress);
                    inv.setCompanyPhone(companyPhone);
                    inv.setCompanyBank(companyBank);
                    inv.setCompanyAccount(companyAccount);
                }
                orderInvoiceMapper.insert(inv);
            } else {
                OrderInvoice info = orderInvoiceMapper.selectOne(Wrappers.<OrderInvoice>lambdaQuery()
                        .eq(OrderInvoice::getOrderId, orderId).eq(OrderInvoice::getUserId, userId).last("limit 1"));
                if (info == null) throw new IllegalStateException("该发票申请不存在");
                if (info.getStatus() != null && info.getStatus() == 1) {
                    throw new IllegalStateException("该发票申请已通过审核，不能修改");
                }
                OrderInvoice upd = new OrderInvoice();
                upd.setId(info.getId());
                upd.setInvoiceType(invoiceType);
                upd.setTitleType(titleType);
                upd.setCompanyName(companyName);
                upd.setInvoiceContent(invoiceContent);
                upd.setAmount(amount);
                upd.setMobile(mobile);
                upd.setEmail(email);
                upd.setStatus(0);
                if (info.getApplyReply() != null && !info.getApplyReply().isEmpty()) upd.setApplyReply("");
                if (titleType == 2) {
                    upd.setCompanyCode(companyCode);
                    upd.setCompanyAddress(companyAddress);
                    upd.setCompanyPhone(companyPhone);
                    upd.setCompanyBank(companyBank);
                    upd.setCompanyAccount(companyAccount);
                }
                orderInvoiceMapper.updateById(upd);
            }

            // 回写订单发票信息（对齐 $order->save(['invoice_data' => $order_invoice])）
            Map<String, Object> orderInvoiceData = new LinkedHashMap<>();
            orderInvoiceData.put("user_id", userId);
            orderInvoiceData.put("order_id", orderId);
            orderInvoiceData.put("invoice_type", invoiceType);
            orderInvoiceData.put("title_type", titleType);
            orderInvoiceData.put("company_name", companyName);
            orderInvoiceData.put("invoice_content", invoiceContent);
            orderInvoiceData.put("amount", amountStr);
            orderInvoiceData.put("mobile", mobile);
            orderInvoiceData.put("email", email);
            orderInvoiceData.put("status", 0);
            if (titleType == 2) {
                orderInvoiceData.put("company_code", companyCode);
                orderInvoiceData.put("company_address", companyAddress);
                orderInvoiceData.put("company_phone", companyPhone);
                orderInvoiceData.put("company_bank", companyBank);
                orderInvoiceData.put("company_account", companyAccount);
            }
            Order updOrder = new Order();
            updOrder.setOrderId(orderId);
            updOrder.setInvoiceData(toJson(orderInvoiceData));
            orderMapper.updateById(updOrder);
            return R.ok(true);
        } catch (IllegalStateException e) {
            return R.fail(e.getMessage());
        }
    }

    private static String strOr(Map<String, Object> b, String def, String camelKey, String snakeKey) {
        Object v = pick(b, camelKey, snakeKey);
        return v == null ? def : String.valueOf(v);
    }

    private static String strOfAny(Map<String, Object> b, String camelKey, String snakeKey) {
        Object v = pick(b, camelKey, snakeKey);
        return v == null ? "" : String.valueOf(v);
    }

    private static int intValOr(Map<String, Object> b, int def, String camelKey, String snakeKey) {
        Integer i = intVal(pick(b, camelKey, snakeKey));
        return i == null ? def : i;
    }

    private static Integer firstIntOf(Map<String, Object> b, String k1, String k2, String k3) {
        if (b == null) return null;
        Integer i = intVal(pick(b, k1, k2));
        if (i == null) i = intVal(pick(b, k2, k3));
        return i;
    }

    private static Object pick(Map<String, Object> b, String key1, String key2) {
        if (b == null) return null;
        if (b.containsKey(key1) && b.get(key1) != null) return b.get(key1);
        if (b.containsKey(key2) && b.get(key2) != null) return b.get(key2);
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> parseJson(Object obj) {
        if (obj == null) return new LinkedHashMap<>();
        String s = String.valueOf(obj).trim();
        if (s.isEmpty()) return new LinkedHashMap<>();
        try {
            Object parsed = new com.fasterxml.jackson.databind.ObjectMapper().readValue(s, Object.class);
            if (parsed instanceof Map<?, ?> m) {
                Map<String, Object> out = new LinkedHashMap<>();
                for (Map.Entry<?, ?> e : m.entrySet()) out.put(String.valueOf(e.getKey()), e.getValue());
                return out;
            }
        } catch (Exception ignored) {
        }
        return new LinkedHashMap<>();
    }

    // ===== 企业认证 user/company/* =====
    @PostMapping("/api/user/company/apply")
    public R<Object> companyApply(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        UserCompany exist = userCompanyMapper.selectOne(Wrappers.<UserCompany>lambdaQuery()
                .eq(UserCompany::getUserId, userId).orderByDesc(UserCompany::getId).last("limit 1"));
        UserCompany c = exist == null ? new UserCompany() : exist;
        Object dataObj = body.get("company_data");
        String data = dataObj == null ? "" : toJson(dataObj);
        Map<String, Object> dm = dataObj instanceof Map ? (Map<String, Object>) dataObj : new HashMap<>();
        c.setUserId(userId);
        c.setType(intVal(body.get("type")) == null ? 2 : intVal(body.get("type")));
        c.setCompanyData(data);
        c.setContactName(str(dm.get("corporate_name")));
        c.setContactMobile(str(dm.get("contact_phone")));
        c.setCompanyName(str(dm.get("company_name")));
        c.setStatus(1);
        if (exist == null) c.setAddTime(now());
        if (exist == null) userCompanyMapper.insert(c); else userCompanyMapper.updateById(c);
        return R.ok(c);
    }

    @GetMapping("/api/user/company/detail")
    public R<Object> companyDetail(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @RequestParam(required = false, defaultValue = "0") Integer id) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        UserCompany c = userCompanyMapper.selectById(id);
        if (c == null || !Objects.equals(c.getUserId(), userId)) return R.fail("企业认证信息不存在");
        return R.ok(c);
    }

    @GetMapping("/api/user/company/myApply")
    public R<Object> companyMyApply(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        return R.ok(userCompanyMapper.selectOne(Wrappers.<UserCompany>lambdaQuery()
                .eq(UserCompany::getUserId, userId).orderByDesc(UserCompany::getId).last("limit 1")));
    }

    // ===== 签到 user/sign/* =====
    @GetMapping("/api/user/sign/index")
    public R<Map<String, Object>> signIndex(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        List<Sign> signs = signMapper.selectList(Wrappers.<Sign>lambdaQuery()
                .eq(Sign::getUserId, userId).orderByDesc(Sign::getAddTime));
        int continuous = signs.isEmpty() ? 0 : (signs.get(0).getSignNum() == null ? 0 : signs.get(0).getSignNum());
        User u = userMapper.selectById(userId);
        return R.ok(mapOf("sign_num", continuous, "points", u == null ? 0 : u.getPoints(),
                "list", signs));
    }

    @GetMapping("/api/user/sign/sign")
    public R<Map<String, Object>> signIn(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String today = java.time.LocalDate.now().toString();
        Sign latest = signMapper.selectOne(Wrappers.<Sign>lambdaQuery()
                .eq(Sign::getUserId, userId).orderByDesc(Sign::getAddTime).last("limit 1"));
        if (latest != null && latest.getAddTime() != null
                && java.time.LocalDate.ofEpochDay(latest.getAddTime() / 86400L).toString().equals(today)) {
            return R.ok(mapOf("success", 0, "message", "今日已签到"));
        }
        int num = latest == null || latest.getSignNum() == null ? 1 : latest.getSignNum() + 1;
        Sign s = new Sign();
        s.setUserId(userId);
        s.setAddTime(now());
        s.setSignNum(num);
        signMapper.insert(s);
        User u = userMapper.selectById(userId);
        if (u != null) {
            User upd = new User();
            upd.setUserId(userId);
            upd.setPoints((u.getPoints() == null ? 0 : u.getPoints()) + 1);
            userMapper.updateById(upd);
        }
        return R.ok(mapOf("success", 1, "sign_num", num));
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }

    private static Integer firstInt(Map<String, Object> body, String k1, String k2) {
        Object v = body.containsKey(k1) ? body.get(k1) : body.get(k2);
        Integer i = intVal(v);
        return i == null ? 0 : i;
    }
    private static Integer intVal(Object o) {
        if (o == null) return null;
        try { return Integer.valueOf(o.toString()); } catch (Exception e) { return null; }
    }
    private static String toJson(Object o) {
        try { return new ObjectMapper().writeValueAsString(o); }
        catch (Exception e) { return String.valueOf(o); }
    }
    private static int now() { return (int) (System.currentTimeMillis() / 1000); }
    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
