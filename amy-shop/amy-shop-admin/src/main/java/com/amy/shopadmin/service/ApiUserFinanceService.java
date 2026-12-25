package com.amy.shopadmin.service;

import com.amy.shopadmin.common.ShopConfigStore;
import com.amy.shopadmin.common.WechatPayV3Client;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 会员端「资金管理」服务，严格对齐 Tigshop PHP：
 * <ul>
 *   <li>app/service/admin/finance/UserRechargeOrderService.php（充值档位、充值申请、申请记录）</li>
 *   <li>app/service/admin/finance/UserWithdrawApplyService.php（提现账号、提现申请）</li>
 *   <li>app/api/controller/user/RechargeOrder.php、WithdrawApply.php</li>
 * </ul>
 * 返回的 Map 统一使用下划线 key，由 ApiResponseAdvice 转成 uniapp 需要的 camelCase。
 */
@Service
@RequiredArgsConstructor
public class ApiUserFinanceService {

    private static final Map<Integer, String> WITHDRAW_STATUS_TYPE = Map.of(
            0, "待处理", 1, "已完成", 2, "拒绝申请");
    private static final Map<Integer, String> RECHARGE_STATUS_TYPE = Map.of(
            0, "待确认", 1, "已支付", 2, "无效");
    private static final Map<Integer, String> ACCOUNT_TYPE_NAME = Map.of(
            1, "银行卡", 2, "支付宝", 3, "微信");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final RechargeSettingMapper rechargeSettingMapper;
    private final UserRechargeOrderMapper rechargeOrderMapper;
    private final UserWithdrawApplyMapper withdrawApplyMapper;
    private final UserWithdrawAccountMapper withdrawAccountMapper;
    private final PaylogMapper paylogMapper;
    private final UserMapper userMapper;
    private final FinanceFundsService financeFundsService;
    private final ShopConfigStore configStore;
    private final WechatPayV3Client wechatPayV3Client;
    private final ObjectMapper objectMapper;

    // ==================== 充值档位 / 充值申请 / 申请记录 ====================

    /** 对齐 UserRechargeOrderService::getSettingList：只返回 is_show=1 的档位，按 sort_order 升序 */
    public List<Map<String, Object>> rechargeSetting() {
        List<RechargeSetting> list = rechargeSettingMapper.selectList(Wrappers.<RechargeSetting>lambdaQuery()
                .eq(RechargeSetting::getIsShow, 1)
                .orderByAsc(RechargeSetting::getSortOrder)
                .orderByAsc(RechargeSetting::getRechargeId));
        List<Map<String, Object>> out = new ArrayList<>();
        for (RechargeSetting s : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("recharge_id", s.getRechargeId());
            m.put("money", nz(s.getMoney()));
            m.put("discount_money", nz(s.getDiscountMoney()));
            m.put("sort_order", s.getSortOrder());
            m.put("is_show", s.getIsShow());
            out.add(m);
        }
        return out;
    }

    /** 对齐 rechargeOperation：自定义金额按最大不超过该金额的档位赠送，否则按档位 id 取面额 */
    @Transactional(rollbackFor = Exception.class)
    public Integer createRechargeOrder(Integer userId, Integer settingId, BigDecimal customAmount) {
        BigDecimal amount;
        BigDecimal discount;
        if (customAmount != null && customAmount.compareTo(BigDecimal.ZERO) > 0) {
            amount = customAmount;
            List<RechargeSetting> matched = rechargeSettingMapper.selectList(Wrappers.<RechargeSetting>lambdaQuery()
                    .eq(RechargeSetting::getIsShow, 1)
                    .le(RechargeSetting::getMoney, amount)
                    .orderByDesc(RechargeSetting::getMoney));
            discount = matched.isEmpty() ? BigDecimal.ZERO : nz(matched.get(0).getDiscountMoney());
        } else {
            RechargeSetting setting = settingId == null ? null : rechargeSettingMapper.selectOne(
                    Wrappers.<RechargeSetting>lambdaQuery()
                            .eq(RechargeSetting::getRechargeId, settingId)
                            .eq(RechargeSetting::getIsShow, 1));
            if (setting == null || nz(setting.getMoney()).compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalStateException("充值金额错误");
            }
            amount = nz(setting.getMoney());
            discount = nz(setting.getDiscountMoney());
        }
        UserRechargeOrder order = new UserRechargeOrder();
        order.setUserId(userId);
        order.setAmount(amount);
        order.setDiscountMoney(discount);
        order.setAddTime(now());
        order.setStatus(0);
        order.setPostscript("");
        rechargeOrderMapper.insert(order);
        return order.getOrderId();
    }

    /** 对齐 getAccountDetails：合并提现申请与充值订单，按 add_time 倒序后分页 */
    public Map<String, Object> applyRecords(Integer userId, int page, int size) {
        List<Map<String, Object>> all = new ArrayList<>();
        List<UserWithdrawApply> withdraws = withdrawApplyMapper.selectList(
                Wrappers.<UserWithdrawApply>lambdaQuery().eq(UserWithdrawApply::getUserId, userId));
        for (UserWithdrawApply a : withdraws) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "提现");
            m.put("amount", nz(a.getAmount()));
            m.put("add_time", formatTime(a.getAddTime()));
            m.put("postscript", a.getPostscript() == null ? "" : a.getPostscript());
            m.put("status", a.getStatus());
            m.put("status_type", WITHDRAW_STATUS_TYPE.getOrDefault(a.getStatus(), ""));
            all.add(m);
        }
        List<UserRechargeOrder> recharges = rechargeOrderMapper.selectList(
                Wrappers.<UserRechargeOrder>lambdaQuery().eq(UserRechargeOrder::getUserId, userId));
        for (UserRechargeOrder o : recharges) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("type", "充值");
            m.put("amount", nz(o.getAmount()));
            m.put("add_time", formatTime(o.getAddTime()));
            m.put("postscript", o.getPostscript() == null ? "" : o.getPostscript());
            m.put("status", o.getStatus());
            m.put("status_type", RECHARGE_STATUS_TYPE.getOrDefault(o.getStatus(), ""));
            all.add(m);
        }
        all.sort((l, r) -> String.valueOf(r.get("add_time")).compareTo(String.valueOf(l.get("add_time"))));
        int from = Math.max(0, (page - 1) * size);
        int to = Math.min(all.size(), from + size);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", from >= all.size() ? List.of() : all.subList(from, to));
        out.put("total", all.size());
        return out;
    }

    // ==================== 充值支付（对齐 RechargeOrder::paymentList / pay / create / checkStatus） ====================

    /** 可用支付方式，过滤线下支付 */
    public List<String> availablePayments(String clientType) {
        String platform = clientType == null ? "" : clientType.trim();
        boolean miniOrWechat = "miniProgram".equals(platform) || "wechat".equals(platform);
        List<String> list = new ArrayList<>();
        if (configInt("useWechat") == 1) list.add("wechat");
        if (configInt("useAlipay") == 1 && !miniOrWechat) list.add("alipay");
        if (configInt("usePaypal") == 1) list.add("paypal");
        if (list.isEmpty()) list.add("wechat");
        return list;
    }

    /** 充值支付页信息：{order, payment_list} */
    public Map<String, Object> rechargePayInfo(Integer userId, Integer orderId, String clientType) {
        UserRechargeOrder order = requireRecharge(userId, orderId);
        if (order.getStatus() != null && order.getStatus() == 1) {
            throw new IllegalStateException("订单已支付");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order", rechargeOrderView(order));
        result.put("payment_list", availablePayments(clientType));
        return result;
    }

    /** 发起充值支付：写 paylog(order_type=1) 并调微信支付 V3 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createRechargePay(Integer userId, Integer orderId, String type,
                                                String code, String clientType, String clientIp,
                                                String baseUrl) {
        if (isBlank(type)) throw new IllegalStateException("未选择支付方式");
        UserRechargeOrder order = requireRecharge(userId, orderId);
        if (order.getStatus() != null && order.getStatus() == 1) throw new IllegalStateException("订单已支付");
        if (!"wechat".equals(type)) throw new IllegalStateException("支付发起失败：暂未接入该支付方式");

        String openid = "";
        if (!isBlank(code)) openid = wechatPayV3Client.codeToOpenid(code.trim());
        BigDecimal amount = nz(order.getAmount()).add(nz(order.getDiscountMoney()));
        String paySn = "R" + System.currentTimeMillis() + (int) (Math.random() * 9000 + 1000);
        Paylog log = new Paylog();
        log.setPaySn(paySn);
        log.setPayName(type);
        log.setOrderId(order.getOrderId());
        log.setOrderSn(String.valueOf(order.getOrderId()));
        log.setOrderAmount(amount);
        log.setOrderType(1);
        log.setPayAmount(amount);
        log.setPayStatus(0);
        log.setPayCode(type);
        log.setAddTime(now());
        log.setTransactionId("");
        log.setNotifyData("");
        log.setRefundAmount(BigDecimal.ZERO);
        log.setTokenCode("");
        log.setAppid("");
        paylogMapper.insert(log);

        String domain = isBlank(baseUrl) ? "http://127.0.0.1:18080" : baseUrl;
        Map<String, Object> payInfo = wechatPayV3Client.wechatPay(
                "miniProgram".equals(clientType) ? "miniProgram" : "h5",
                paySn, amount, openid, domain + "/api/order/pay/notify", clientIp);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", order.getOrderId());
        result.put("order_amount", amount);
        result.put("pay_info", payInfo);
        return result;
    }

    /** 支付状态轮询：微信已收款时补齐充值订单与用户余额（回调之外的兜底，保证闭环） */
    @Transactional(rollbackFor = Exception.class)
    public Integer checkRechargeStatus(Integer userId, Integer orderId) {
        UserRechargeOrder order = requireRecharge(userId, orderId);
        if (order.getStatus() != null && order.getStatus() == 1) return 1;
        List<Paylog> logs = paylogMapper.selectList(Wrappers.<Paylog>lambdaQuery()
                .eq(Paylog::getOrderType, 1)
                .eq(Paylog::getOrderId, orderId)
                .orderByDesc(Paylog::getPaylogId));
        if (logs.isEmpty()) return 0;
        Paylog log = logs.get(0);
        try {
            Map<String, Object> res = wechatPayV3Client.queryByOutTradeNo(log.getPaySn());
            Object state = res == null ? null : res.get("trade_state");
            if (!"SUCCESS".equals(String.valueOf(state))) return 0;
        } catch (Exception ignored) {
            return 0;
        }
        UserRechargeOrder upd = new UserRechargeOrder();
        upd.setOrderId(order.getOrderId());
        upd.setStatus(1);
        upd.setPaidTime(now());
        rechargeOrderMapper.updateById(upd);
        Paylog logUpd = new Paylog();
        logUpd.setPaylogId(log.getPaylogId());
        logUpd.setPayStatus(1);
        paylogMapper.updateById(logUpd);
        financeFundsService.incBalance(nz(order.getAmount()).add(nz(order.getDiscountMoney())),
                userId, order.getPostscript() == null ? "账户充值" : order.getPostscript());
        return 1;
    }

    // ==================== 提现账号管理 ====================

    /** 对齐 getAccountList */
    public Map<String, Object> withdrawAccountList(Integer userId, int accountType, Integer accountId) {
        List<UserWithdrawAccount> list = withdrawAccountMapper.selectList(
                Wrappers.<UserWithdrawAccount>lambdaQuery()
                        .eq(UserWithdrawAccount::getUserId, userId)
                        .eq(UserWithdrawAccount::getAccountType, accountType)
                        .eq(accountId != null && accountId > 0, UserWithdrawAccount::getAccountId, accountId));
        List<Map<String, Object>> records = new ArrayList<>();
        for (UserWithdrawAccount a : list) records.add(accountView(a));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", records);
        out.put("total", records.size());
        return out;
    }

    public Map<String, Object> withdrawAccountDetail(Integer userId, Integer accountId) {
        UserWithdrawAccount a = withdrawAccountMapper.selectOne(Wrappers.<UserWithdrawAccount>lambdaQuery()
                .eq(UserWithdrawAccount::getUserId, userId)
                .eq(UserWithdrawAccount::getAccountId, accountId));
        return a == null ? new LinkedHashMap<>() : accountView(a);
    }

    /** 对齐 addWithdrawAccount：最多 15 张，同一类型卡号不可重复 */
    public void createWithdrawAccount(Integer userId, Map<String, Object> body) {
        Long count = withdrawAccountMapper.selectCount(Wrappers.<UserWithdrawAccount>lambdaQuery()
                .eq(UserWithdrawAccount::getUserId, userId));
        if (count != null && count > 15) throw new IllegalStateException("最多添加15个卡");
        int type = intOr(body, 1, "accountType", "account_type");
        String no = strOr(body, "", "accountNo", "account_no");
        if (isBlank(no)) throw new IllegalStateException("请填写账号");
        if (existsAccountNo(userId, type, no, null)) throw new IllegalStateException("当前账号已存在");
        UserWithdrawAccount a = new UserWithdrawAccount();
        a.setUserId(userId);
        a.setAccountType(type);
        a.setAccountName(strOr(body, "", "accountName", "account_name"));
        a.setAccountNo(no);
        a.setIdentity(strOr(body, "", "identity"));
        a.setBankName(strOr(body, "", "bankName", "bank_name"));
        withdrawAccountMapper.insert(a);
    }

    /** 对齐 editWithdrawAccount */
    public void updateWithdrawAccount(Integer userId, Map<String, Object> body) {
        int id = intOr(body, 0, "accountId", "account_id");
        if (id <= 0) throw new IllegalStateException("参数缺失");
        int type = intOr(body, 1, "accountType", "account_type");
        String no = strOr(body, "", "accountNo", "account_no");
        if (existsAccountNo(userId, type, no, id)) throw new IllegalStateException("当前账号已存在");
        UserWithdrawAccount a = new UserWithdrawAccount();
        a.setAccountId(id);
        a.setAccountType(type);
        a.setAccountName(strOr(body, "", "accountName", "account_name"));
        a.setAccountNo(no);
        a.setIdentity(strOr(body, "", "identity"));
        a.setBankName(strOr(body, "", "bankName", "bank_name"));
        withdrawAccountMapper.update(a, Wrappers.<UserWithdrawAccount>lambdaUpdate()
                .eq(UserWithdrawAccount::getUserId, userId)
                .eq(UserWithdrawAccount::getAccountId, id));
    }

    /** 对齐 delWithdrawAccount */
    public boolean delWithdrawAccount(Integer userId, Integer accountId) {
        if (accountId == null || accountId <= 0) throw new IllegalStateException("参数缺失");
        return withdrawAccountMapper.delete(Wrappers.<UserWithdrawAccount>lambdaQuery()
                .eq(UserWithdrawAccount::getUserId, userId)
                .eq(UserWithdrawAccount::getAccountId, accountId)) > 0;
    }

    // ==================== 提现申请 ====================

    /** 对齐 updateUserWithdrawApplyPc：校验可用余额 → 写申请 → 冻结余额 → 扣余额 */
    @Transactional(rollbackFor = Exception.class)
    public void applyWithdraw(Integer userId, Map<String, Object> body) {
        Object rawAccount = pick(body, "accountData", "account_data");
        if (!(rawAccount instanceof Map<?, ?> accountData) || accountData.isEmpty()) {
            throw new IllegalStateException("请填写提现账号信息");
        }
        BigDecimal amount = decimal(pick(body, "amount"));
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("请输入提现金额");
        }
        User user = userMapper.selectById(userId);
        BigDecimal balance = user == null ? BigDecimal.ZERO : nz(user.getBalance());
        if (amount.compareTo(balance) > 0) throw new IllegalStateException("提现金额大于账户的可用余额");

        String accountJson;
        try {
            accountJson = objectMapper.writeValueAsString(accountData);
        } catch (Exception e) {
            throw new IllegalStateException("提现账号信息格式错误");
        }
        UserWithdrawApply apply = new UserWithdrawApply();
        apply.setUserId(userId);
        apply.setAmount(amount);
        apply.setAddTime(now());
        apply.setStatus(0);
        apply.setPostscript("");
        apply.setAccountDataRaw(accountJson);
        withdrawApplyMapper.insert(apply);

        financeFundsService.incFrozenBalance(amount, userId, "提现冻结余额");
        financeFundsService.decBalance(amount, userId, "提现扣除余额");
    }

    // ==================== 工具 ====================

    private UserRechargeOrder requireRecharge(Integer userId, Integer orderId) {
        if (orderId == null || orderId <= 0) throw new IllegalStateException("参数缺失");
        UserRechargeOrder order = rechargeOrderMapper.selectOne(Wrappers.<UserRechargeOrder>lambdaQuery()
                .eq(UserRechargeOrder::getOrderId, orderId)
                .eq(UserRechargeOrder::getUserId, userId));
        if (order == null) throw new IllegalStateException("充值申请不存在");
        return order;
    }

    private boolean existsAccountNo(Integer userId, int type, String no, Integer excludeId) {
        if (isBlank(no)) return false;
        return withdrawAccountMapper.selectCount(Wrappers.<UserWithdrawAccount>lambdaQuery()
                .eq(UserWithdrawAccount::getUserId, userId)
                .eq(UserWithdrawAccount::getAccountType, type)
                .eq(UserWithdrawAccount::getAccountNo, no)
                .ne(excludeId != null, UserWithdrawAccount::getAccountId, excludeId)) > 0;
    }

    private Map<String, Object> accountView(UserWithdrawAccount a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("account_id", a.getAccountId());
        m.put("user_id", a.getUserId());
        m.put("account_type", a.getAccountType());
        m.put("account_type_name", ACCOUNT_TYPE_NAME.getOrDefault(a.getAccountType(), ""));
        m.put("account_name", a.getAccountName() == null ? "" : a.getAccountName());
        m.put("account_no", a.getAccountNo() == null ? "" : a.getAccountNo());
        m.put("identity", a.getIdentity() == null ? "" : a.getIdentity());
        m.put("bank_name", a.getBankName() == null ? "" : a.getBankName());
        return m;
    }

    private Map<String, Object> rechargeOrderView(UserRechargeOrder o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("order_id", o.getOrderId());
        m.put("user_id", o.getUserId());
        m.put("amount", nz(o.getAmount()));
        m.put("discount_money", nz(o.getDiscountMoney()));
        m.put("add_time", formatTime(o.getAddTime()));
        m.put("paid_time", formatTime(o.getPaidTime()));
        m.put("postscript", o.getPostscript() == null ? "" : o.getPostscript());
        m.put("status", o.getStatus());
        m.put("status_type", RECHARGE_STATUS_TYPE.getOrDefault(o.getStatus(), ""));
        return m;
    }

    private int configInt(String code) {
        String raw = configStore.raw(code);
        if (raw == null || raw.isBlank()) return 0;
        try {
            return Integer.parseInt(raw.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static Object pick(Map<String, Object> body, String... keys) {
        if (body == null) return null;
        for (String k : keys) {
            Object v = body.get(k);
            if (v != null) return v;
        }
        return null;
    }

    private static String strOr(Map<String, Object> body, String def, String... keys) {
        Object v = pick(body, keys);
        return v == null ? def : String.valueOf(v);
    }

    private static int intOr(Map<String, Object> body, int def, String... keys) {
        Object v = pick(body, keys);
        if (v == null) return def;
        try {
            return (int) Double.parseDouble(String.valueOf(v));
        } catch (Exception e) {
            return def;
        }
    }

    private static BigDecimal decimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    private static String formatTime(Integer ts) {
        if (ts == null || ts <= 0) return "";
        return LocalDateTime.ofInstant(Instant.ofEpochSecond(ts), ZoneId.systemDefault()).format(TIME_FORMAT);
    }
}
