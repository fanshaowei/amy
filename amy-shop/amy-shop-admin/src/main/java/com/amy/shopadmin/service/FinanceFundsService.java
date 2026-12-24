package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 财务 - 会员资金管理服务（对齐 Tigshop）
 * 资金总览 AccountPanelService、提现管理 UserWithdrawApplyService、充值管理 UserRechargeOrderService、
 * 余额变动 UserBalanceLogService / UserService 的余额与冻结余额操作。
 */
@Service
@RequiredArgsConstructor
public class FinanceFundsService {

    private static final Map<Integer, String> WITHDRAW_STATUS_TYPE = Map.of(
            0, "待处理", 1, "已完成", 2, "拒绝申请");

    private static final Map<Integer, String> RECHARGE_STATUS_TYPE = Map.of(
            0, "待确认", 1, "已支付", 2, "无效");

    private static final Map<String, String> WITHDRAW_SORT_COLUMNS = Map.ofEntries(
            Map.entry("id", "id"),
            Map.entry("userId", "user_id"), Map.entry("user_id", "user_id"),
            Map.entry("amount", "amount"),
            Map.entry("addTime", "add_time"), Map.entry("add_time", "add_time"),
            Map.entry("finishedTime", "finished_time"), Map.entry("finished_time", "finished_time"),
            Map.entry("status", "status"));

    private static final Map<String, String> RECHARGE_SORT_COLUMNS = Map.ofEntries(
            Map.entry("orderId", "order_id"), Map.entry("order_id", "order_id"),
            Map.entry("userId", "user_id"), Map.entry("user_id", "user_id"),
            Map.entry("amount", "amount"),
            Map.entry("discountMoney", "discount_money"), Map.entry("discount_money", "discount_money"),
            Map.entry("addTime", "add_time"), Map.entry("add_time", "add_time"),
            Map.entry("paidTime", "paid_time"), Map.entry("paid_time", "paid_time"),
            Map.entry("status", "status"));

    private final UserRechargeOrderMapper rechargeMapper;
    private final UserWithdrawApplyMapper withdrawMapper;
    private final UserWithdrawAccountMapper withdrawAccountMapper;
    private final UserBalanceLogMapper balanceLogMapper;
    private final UserMapper userMapper;
    private final OrderMapper orderMapper;
    private final ObjectMapper objectMapper;

    // ==================== 资金总览 ====================

    /** 对齐 AccountPanelService::getFilterResult */
    public Map<String, Object> accountPanel(String searchStartDate, String searchEndDate) {
        Integer start = parseTime(searchStartDate, false);
        Integer end = parseTime(searchEndDate, true);
        boolean hasRange = start != null && end != null;

        Map<String, Object> account = new LinkedHashMap<>();
        account.put("voucherAmount", sumRechargePaid(start, end, hasRange));
        account.put("toCashAmount", sumWithdrawFinished(start, end, hasRange));
        account.put("balance", sumBalanceLog(hasRange, start, end, "balance"));
        account.put("frozenMoney", sumBalanceLog(hasRange, start, end, "frozen_balance"));
        account.put("surplus", sumOrderField(hasRange, start, end, "balance"));
        account.put("usePoints", sumOrderField(hasRange, start, end, "use_points"));
        return account;
    }

    private BigDecimal sumRechargePaid(Integer start, Integer end, boolean hasRange) {
        QueryWrapper<UserRechargeOrder> q = new QueryWrapper<>();
        q.select("IFNULL(SUM(amount), 0) AS total").eq("status", 1);
        if (hasRange) {
            q.ge("paid_time", start).le("paid_time", end);
        }
        return firstTotal(rechargeMapper.selectMaps(q));
    }

    private BigDecimal sumWithdrawFinished(Integer start, Integer end, boolean hasRange) {
        QueryWrapper<UserWithdrawApply> q = new QueryWrapper<>();
        q.select("IFNULL(SUM(amount), 0) AS total").eq("status", 1);
        if (hasRange) {
            q.ge("finished_time", start).le("finished_time", end);
        }
        return firstTotal(withdrawMapper.selectMaps(q));
    }

    private BigDecimal sumBalanceLog(boolean hasRange, Integer start, Integer end, String column) {
        QueryWrapper<UserBalanceLog> q = new QueryWrapper<>();
        q.select("IFNULL(SUM(" + column + "), 0) AS total");
        if (hasRange) {
            q.ge("change_time", start).le("change_time", end);
        }
        return firstTotal(balanceLogMapper.selectMaps(q));
    }

    private BigDecimal sumOrderField(boolean hasRange, Integer start, Integer end, String column) {
        QueryWrapper<Order> q = new QueryWrapper<>();
        q.select("IFNULL(SUM(" + column + "), 0) AS total");
        if (hasRange) {
            q.ge("add_time", start).le("add_time", end);
        }
        return firstTotal(orderMapper.selectMaps(q));
    }

    private static BigDecimal firstTotal(List<Map<String, Object>> maps) {
        if (maps == null || maps.isEmpty()) return BigDecimal.ZERO;
        Object v = maps.get(0).get("total");
        return toDecimal(v);
    }

    // ==================== 提现申请 ====================

    /** 对齐 UserWithdrawApplyService::getFilterResult / getFilterCount */
    public Page<UserWithdrawApply> listWithdraw(String keyword, Integer status, Integer userId,
                                                int page, int size, String sortField, String sortOrder) {
        Page<UserWithdrawApply> p = new Page<>(page, size);
        QueryWrapper<UserWithdrawApply> q = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            List<Integer> userIds = matchUserIds(keyword.trim());
            if (userIds.isEmpty()) {
                p.setRecords(List.of());
                p.setTotal(0);
                return p;
            }
            q.in("user_id", userIds);
        }
        if (status != null && status > -1) q.eq("status", status);
        if (userId != null && userId > 0) q.eq("user_id", userId);
        String column = WITHDRAW_SORT_COLUMNS.getOrDefault(sortField == null ? "" : sortField, "id");
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        q.orderBy(true, asc, column);
        Page<UserWithdrawApply> res = withdrawMapper.selectPage(p, q);
        enrichWithdraw(res.getRecords());
        return res;
    }

    public UserWithdrawApply detailWithdraw(Integer id) {
        UserWithdrawApply apply = id == null ? null : withdrawMapper.selectById(id);
        if (apply == null) throw new IllegalArgumentException("提现申请不存在");
        enrichWithdraw(List.of(apply));
        return apply;
    }

    @Transactional(rollbackFor = Exception.class)
    public void createWithdraw(Map<String, Object> body) {
        String postscript = str(pick(body, "postscript"));
        if (postscript != null && postscript.length() > 80) {
            throw new IllegalArgumentException("管理员备注最多80个字符");
        }
        Integer userId = intVal(pick(body, "userId", "user_id"));
        BigDecimal amount = dec(pick(body, "amount"));
        Integer status = intVal(pick(body, "status"));
        if (userId == null) userId = 0;
        if (status == null) status = 0;
        if (amount == null) amount = BigDecimal.ZERO;

        // 对齐原版：提现金额不能大于账户可用余额
        User user = userMapper.selectById(userId);
        BigDecimal balance = user == null || user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        if (amount.compareTo(balance) > 0) {
            throw new IllegalArgumentException("提现金额大于账户的可用余额");
        }
        Map<String, Object> accountData = normalizeAccountMap(pick(body, "accountData", "account_data"));
        int now = now();
        UserWithdrawApply apply = new UserWithdrawApply();
        apply.setUserId(userId);
        apply.setAmount(amount);
        apply.setAddTime(now);
        apply.setFinishedTime(status == 1 ? now : 0);
        apply.setPostscript(postscript == null ? "" : postscript);
        apply.setStatus(status);
        apply.setAccountDataRaw(writeAccountingJson(accountData));
        withdrawMapper.insert(apply);

        if (status == 0 || status == 1) {
            UserWithdrawAccount account = new UserWithdrawAccount();
            account.setUserId(userId);
            account.setAccountType(intVal(accountData.get("accountType")) == null
                    ? 1 : intVal(accountData.get("accountType")));
            account.setAccountName(nvl(str(accountData.get("accountName"))));
            account.setAccountNo(nvl(str(accountData.get("accountNo"))));
            account.setIdentity(nvl(str(accountData.get("identity"))));
            account.setBankName(nvl(str(accountData.get("bankName"))));
            withdrawAccountMapper.insert(account);
        }
        if (status == 0) {
            // 待处理：增加冻结余额，扣除可用余额
            incFrozenBalance(amount, userId, "提现冻结余额");
            decBalance(amount, userId, "提现扣除余额");
        } else if (status == 1) {
            decBalance(amount, userId, "提现扣除余额");
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateWithdraw(Map<String, Object> body) {
        String postscript = str(pick(body, "postscript"));
        if (postscript != null && postscript.length() > 80) {
            throw new IllegalArgumentException("管理员备注最多80个字符");
        }
        Integer status = intVal(pick(body, "status"));
        if (status == null) status = 0;
        Integer id = intVal(pick(body, "id"));
        if (id == null || id <= 0) throw new IllegalArgumentException("#id错误");
        UserWithdrawApply apply = withdrawMapper.selectById(id);
        if (apply == null) throw new IllegalArgumentException("提现申请不存在");
        if (apply.getStatus() != null && apply.getStatus() > 0) {
            throw new IllegalArgumentException("该笔提现申请已完成，不能修改");
        }
        int now = now();
        UpdateWrapper<UserWithdrawApply> uw = new UpdateWrapper<UserWithdrawApply>()
                .eq("id", id)
                .set("status", status)
                .set("postscript", postscript == null ? "" : postscript);
        if (status == 1) uw.set("finished_time", now);
        withdrawMapper.update(null, uw);
        balanceOperation(apply, status);
    }

    /** 对齐 UserWithdrawApplyService::balanceOperation */
    private void balanceOperation(UserWithdrawApply apply, int newStatus) {
        BigDecimal amount = apply.getAmount() == null ? BigDecimal.ZERO : apply.getAmount();
        Integer userId = apply.getUserId();
        if (newStatus == 1) {
            decFrozenBalance(amount, userId, "提现审核通过扣减冻结余额");
        } else if (newStatus == 2) {
            incBalance(amount, userId, "提现审核拒绝返回余额");
            decFrozenBalance(amount, userId, "提现审核拒绝扣减冻结余额");
        }
    }

    public void deleteWithdraw(Integer id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("#id错误");
        withdrawMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteWithdraw(List<Integer> ids, String type) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("未选择项目");
        if (!"del".equals(type)) throw new IllegalArgumentException("#type 错误");
        for (Integer id : ids) deleteWithdraw(id);
    }

    private void enrichWithdraw(List<UserWithdrawApply> list) {
        if (list == null || list.isEmpty()) return;
        Set<Integer> userIds = new LinkedHashSet<>();
        for (UserWithdrawApply a : list) {
            if (a.getUserId() != null) userIds.add(a.getUserId());
            a.setAccountData(parseAccountData(a.getAccountDataRaw()));
            a.setStatusType(WITHDRAW_STATUS_TYPE.getOrDefault(a.getStatus() == null ? -1 : a.getStatus(), ""));
        }
        Map<Integer, User> userMap = loadUsers(userIds);
        for (UserWithdrawApply a : list) {
            User u = userMap.get(a.getUserId());
            Map<String, Object> um = userBrief(u);
            a.setUser(um);
            a.setUsername(u == null ? "" : nvl(u.getUsername()));
        }
    }

    // ==================== 充值申请 ====================

    /** 对齐 UserRechargeOrderService::getFilterResult / getFilterCount */
    public Page<UserRechargeOrder> listRecharge(String keyword, Integer status, Integer userId,
                                                int page, int size, String sortField, String sortOrder) {
        Page<UserRechargeOrder> p = new Page<>(page, size);
        QueryWrapper<UserRechargeOrder> q = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            List<Integer> userIds = matchUserIds(keyword.trim());
            if (userIds.isEmpty()) {
                p.setRecords(List.of());
                p.setTotal(0);
                return p;
            }
            q.in("user_id", userIds);
        }
        if (status != null && status != -1) q.eq("status", status);
        if (userId != null && userId > 0) q.eq("user_id", userId);
        String column = RECHARGE_SORT_COLUMNS.getOrDefault(sortField == null ? "" : sortField, "order_id");
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        q.orderBy(true, asc, column);
        Page<UserRechargeOrder> res = rechargeMapper.selectPage(p, q);
        enrichRecharge(res.getRecords());
        return res;
    }

    public UserRechargeOrder detailRecharge(Integer id) {
        UserRechargeOrder order = id == null ? null : rechargeMapper.selectById(id);
        if (order == null) throw new IllegalArgumentException("充值申请不存在");
        enrichRecharge(List.of(order));
        return order;
    }

    @Transactional(rollbackFor = Exception.class)
    public void createRecharge(Map<String, Object> body) {
        Integer userId = intVal(pick(body, "userId", "user_id"));
        BigDecimal amount = dec(pick(body, "amount"));
        String postscript = str(pick(body, "postscript"));
        Integer status = intVal(pick(body, "status"));
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("充值金额必须大于0");
        }
        UserRechargeOrder order = new UserRechargeOrder();
        order.setUserId(userId == null ? 0 : userId);
        order.setAmount(amount);
        order.setDiscountMoney(BigDecimal.ZERO);
        order.setAddTime(now());
        order.setPaidTime(0);
        order.setPostscript(postscript == null ? "" : postscript);
        order.setStatus(status == null ? 0 : status);
        rechargeMapper.insert(order);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateRecharge(Map<String, Object> body) {
        Integer status = intVal(pick(body, "status"));
        if (status == null) status = 0;
        String postscript = str(pick(body, "postscript"));
        Integer id = intVal(pick(body, "id", "orderId", "order_id"));
        if (id == null || id <= 0) throw new IllegalArgumentException("#id错误");
        UserRechargeOrder order = rechargeMapper.selectById(id);
        if (order == null) throw new IllegalArgumentException("充值申请不存在");
        if (order.getStatus() != null && order.getStatus() == 1) {
            throw new IllegalArgumentException("该笔充值申请已支付，不能修改");
        }
        UpdateWrapper<UserRechargeOrder> uw = new UpdateWrapper<UserRechargeOrder>()
                .eq("order_id", id)
                .set("status", status)
                .set("postscript", postscript == null ? "" : postscript);
        if (status == 1) uw.set("paid_time", now());
        rechargeMapper.update(null, uw);
        if (status == 1) {
            BigDecimal amount = order.getAmount() == null ? BigDecimal.ZERO : order.getAmount();
            BigDecimal discount = order.getDiscountMoney() == null ? BigDecimal.ZERO : order.getDiscountMoney();
            incBalance(amount.add(discount), order.getUserId(), postscript == null ? "" : postscript);
        }
    }

    public void deleteRecharge(Integer id) {
        if (id == null || id <= 0) throw new IllegalArgumentException("#id错误");
        rechargeMapper.deleteById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteRecharge(List<Integer> ids, String type) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("未选择项目");
        if (!"del".equals(type)) throw new IllegalArgumentException("#type 错误");
        for (Integer id : ids) deleteRecharge(id);
    }

    private void enrichRecharge(List<UserRechargeOrder> list) {
        if (list == null || list.isEmpty()) return;
        Set<Integer> userIds = new LinkedHashSet<>();
        for (UserRechargeOrder o : list) {
            if (o.getUserId() != null) userIds.add(o.getUserId());
            o.setStatusType(RECHARGE_STATUS_TYPE.getOrDefault(o.getStatus() == null ? -1 : o.getStatus(), ""));
        }
        Map<Integer, User> userMap = loadUsers(userIds);
        for (UserRechargeOrder o : list) {
            o.setUser(userBrief(userMap.get(o.getUserId())));
        }
    }

    // ==================== 余额 / 冻结余额操作（对齐 UserService / UserBalanceLogService） ====================

    /** 加余额 */
    public boolean incBalance(BigDecimal amount, Integer userId, String changeDesc) {
        User user = requireUser(userId);
        BigDecimal bal = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal oldBalance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal frozen = user.getFrozenBalance() == null ? BigDecimal.ZERO : user.getFrozenBalance();
        BigDecimal newBalance = oldBalance.add(bal);

        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(userId);
        log.setBalance(bal);
        log.setFrozenBalance(BigDecimal.ZERO);
        log.setChangeDesc(changeDesc);
        log.setChangeType(1);
        log.setNewBalance(newBalance);
        log.setNewFrozenBalance(frozen);
        log.setBeforeFrozenBalance(frozen);
        log.setAfterFrozenBalance(frozen);
        log.setAfterBalance(newBalance);
        log.setChangeTime(now());
        balanceLogMapper.insert(log);

        User upd = new User();
        upd.setUserId(userId);
        upd.setBalance(newBalance);
        userMapper.updateById(upd);
        return true;
    }

    /** 减余额 */
    public boolean decBalance(BigDecimal amount, Integer userId, String changeDesc) {
        User user = requireUser(userId);
        BigDecimal bal = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal oldBalance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal frozen = user.getFrozenBalance() == null ? BigDecimal.ZERO : user.getFrozenBalance();
        BigDecimal newBalance = oldBalance.subtract(bal);

        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(userId);
        log.setBalance(bal);
        log.setFrozenBalance(BigDecimal.ZERO);
        log.setChangeDesc(changeDesc);
        log.setChangeType(2);
        log.setNewBalance(newBalance);
        log.setNewFrozenBalance(frozen);
        log.setBeforeFrozenBalance(frozen);
        log.setAfterFrozenBalance(frozen);
        log.setAfterBalance(newBalance);
        log.setChangeTime(now());
        balanceLogMapper.insert(log);

        User upd = new User();
        upd.setUserId(userId);
        upd.setBalance(newBalance);
        userMapper.updateById(upd);
        return true;
    }

    /** 增加冻结余额 */
    public boolean incFrozenBalance(BigDecimal amount, Integer userId, String changeDesc) {
        User user = requireUser(userId);
        BigDecimal fro = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal balance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal oldFrozen = user.getFrozenBalance() == null ? BigDecimal.ZERO : user.getFrozenBalance();
        BigDecimal newFrozen = oldFrozen.add(fro);

        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(userId);
        log.setBalance(BigDecimal.ZERO);
        log.setFrozenBalance(fro);
        log.setChangeDesc(changeDesc);
        log.setChangeType(1);
        log.setNewBalance(balance);
        log.setNewFrozenBalance(newFrozen);
        log.setBeforeFrozenBalance(oldFrozen);
        log.setAfterFrozenBalance(newFrozen);
        log.setAfterBalance(balance);
        log.setChangeTime(now());
        balanceLogMapper.insert(log);

        User upd = new User();
        upd.setUserId(userId);
        upd.setFrozenBalance(newFrozen);
        userMapper.updateById(upd);
        return true;
    }

    /** 扣除冻结余额 */
    public boolean decFrozenBalance(BigDecimal amount, Integer userId, String changeDesc) {
        User user = requireUser(userId);
        BigDecimal fro = amount == null ? BigDecimal.ZERO : amount;
        BigDecimal balance = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal oldFrozen = user.getFrozenBalance() == null ? BigDecimal.ZERO : user.getFrozenBalance();
        BigDecimal newFrozen = oldFrozen.subtract(fro);

        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(userId);
        log.setBalance(BigDecimal.ZERO);
        log.setFrozenBalance(fro);
        log.setChangeDesc(changeDesc);
        log.setChangeType(2);
        log.setNewBalance(balance);
        log.setNewFrozenBalance(newFrozen);
        log.setBeforeFrozenBalance(oldFrozen);
        log.setAfterFrozenBalance(newFrozen);
        log.setAfterBalance(balance);
        log.setChangeTime(now());
        balanceLogMapper.insert(log);

        User upd = new User();
        upd.setUserId(userId);
        upd.setFrozenBalance(newFrozen);
        userMapper.updateById(upd);
        return true;
    }

    private User requireUser(Integer userId) {
        User user = userId == null ? null : userMapper.selectById(userId);
        if (user == null) throw new IllegalArgumentException("用户不存在");
        return user;
    }

    // ==================== 辅助 ====================

    private List<Integer> matchUserIds(String keyword) {
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery()
                .select(User::getUserId)
                .like(User::getUsername, keyword));
        List<Integer> ids = new ArrayList<>();
        for (User u : users) if (u.getUserId() != null) ids.add(u.getUserId());
        return ids;
    }

    private Map<Integer, User> loadUsers(Set<Integer> ids) {
        Map<Integer, User> map = new HashMap<>();
        if (ids == null || ids.isEmpty()) return map;
        List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery().in(User::getUserId, ids));
        for (User u : users) map.put(u.getUserId(), u);
        return map;
    }

    private static Map<String, Object> userBrief(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (u == null) return m;
        m.put("userId", u.getUserId());
        m.put("username", u.getUsername());
        m.put("nickname", u.getNickname());
        m.put("mobile", u.getMobile());
        return m;
    }

    private Map<String, Object> parseAccountData(String raw) {
        if (raw == null || raw.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> parsed = objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
            return camelizeKeys(parsed);
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }

    private String writeAccountingJson(Map<String, Object> accountData) {
        try {
            return objectMapper.writeValueAsString(accountData);
        } catch (Exception e) {
            return "{}";
        }
    }

    /** 入参 accountData/account_data 归一化为 camelCase 标准字段 */
    @SuppressWarnings("unchecked")
    private Map<String, Object> normalizeAccountMap(Object value) {
        Map<String, Object> src = new LinkedHashMap<>();
        if (value instanceof Map<?, ?> m) {
            for (Map.Entry<?, ?> e : m.entrySet()) {
                src.put(String.valueOf(e.getKey()), e.getValue());
            }
        } else if (value instanceof String s && !s.isBlank()) {
            try {
                src = objectMapper.readValue(s, new TypeReference<Map<String, Object>>() {});
            } catch (Exception ignored) {
                // 非 JSON 字符串按空账号信息处理
            }
        }
        Map<String, Object> srcCamel = camelizeKeys(src);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("accountType", intVal(pick(srcCamel, "accountType", "account_type")));
        out.put("accountName", nvl(str(pick(srcCamel, "accountName", "account_name"))));
        out.put("accountNo", nvl(str(pick(srcCamel, "accountNo", "account_no"))));
        out.put("identity", nvl(str(pick(srcCamel, "identity"))));
        out.put("bankName", nvl(str(pick(srcCamel, "bankName", "bank_name"))));
        return out;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> camelizeKeys(Map<String, Object> src) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (src == null) return out;
        for (Map.Entry<String, Object> e : src.entrySet()) {
            String key = toCamel(e.getKey());
            Object val = e.getValue();
            if (val instanceof Map<?, ?> nested) {
                Map<String, Object> nestedSrc = new LinkedHashMap<>();
                nested.forEach((k, v) -> nestedSrc.put(String.valueOf(k), v));
                val = camelizeKeys(nestedSrc);
            }
            out.put(key, val);
        }
        return out;
    }

    private static String toCamel(String key) {
        if (key == null || key.indexOf('_') < 0) return key;
        StringBuilder sb = new StringBuilder(key.length());
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }

    /** 原版 Time::toTime + 86400：结束日期按次日零点（BETWEEN 闭区间） */
    private static Integer parseTime(String text, boolean endOfDay) {
        if (text == null || text.trim().isEmpty()) return null;
        String s = text.trim();
        try {
            if (s.matches("^\\d+$")) {
                long sec = Long.parseLong(s);
                return (int) (endOfDay ? sec + 86400 : sec);
            }
            LocalDate date;
            if (s.length() > 10) {
                LocalDateTime dt = LocalDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                date = dt.toLocalDate();
            } else {
                date = LocalDate.parse(s.length() == 7 ? s + "-01" : s,
                        DateTimeFormatter.ofPattern(s.length() == 7 ? "yyyy-MM" : "yyyy-MM-dd"));
            }
            long sec = date.atStartOfDay(ZoneId.systemDefault()).toEpochSecond();
            return (int) (endOfDay ? sec + 86400 : sec);
        } catch (Exception e) {
            return null;
        }
    }

    private static int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    private static Object pick(Map<String, Object> map, String... keys) {
        if (map == null) return null;
        for (String k : keys) {
            if (map.containsKey(k) && map.get(k) != null) return map.get(k);
        }
        return null;
    }

    private static String str(Object v) {
        if (v == null) return null;
        if (v instanceof String s) return s;
        return String.valueOf(v);
    }

    private static String nvl(String v) {
        return v == null ? "" : v;
    }

    private static Integer intVal(Object v) {
        if (v == null) return null;
        if (v instanceof Number n) return n.intValue();
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try {
            return Integer.valueOf(s);
        } catch (Exception e) {
            try {
                return new BigDecimal(s).intValue();
            } catch (Exception ignored) {
                return null;
            }
        }
    }

    private static BigDecimal dec(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        String s = String.valueOf(v).trim();
        if (s.isEmpty()) return null;
        try {
            return new BigDecimal(s);
        } catch (Exception e) {
            return null;
        }
    }

    private static BigDecimal toDecimal(Object v) {
        if (v == null) return BigDecimal.ZERO;
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        try {
            return new BigDecimal(String.valueOf(v));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}
