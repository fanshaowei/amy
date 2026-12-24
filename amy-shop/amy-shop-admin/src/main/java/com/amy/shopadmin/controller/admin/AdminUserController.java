package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

/** 后台会员管理（对齐 Tigshop adminapi user/user） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/user")
public class AdminUserController extends BaseController {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "userId", "user_id", "username", "username", "points", "points",
            "balance", "balance", "orderCount", "order_count", "orderAmount", "order_amount",
            "regTime", "reg_time"
    );

    /** 账目明细排序列白名单（原版 sort_field 支持驼峰与下划线两种写法） */
    private static final Map<String, String> LOG_SORT_COLUMNS = Map.of(
            "logId", "log_id", "log_id", "log_id",
            "changeTime", "change_time", "change_time", "change_time",
            "balance", "balance", "frozenBalance", "frozen_balance",
            "frozen_balance", "frozen_balance", "points", "points",
            "changeType", "change_type", "changeDesc", "change_desc"
    );

    private final UserMapper userMapper;
    private final UserRankMapper userRankMapper;
    private final UserBalanceLogMapper balanceLogMapper;
    private final UserPointsLogMapper pointsLogMapper;
    private final UserGrowthPointsLogMapper growthPointsLogMapper;
    private final UserAddressMapper addressMapper;
    private final OrderMapper orderMapper;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    /** 列表 */
    @RequiresPermissions("shop:user:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "0") Integer fromTag,
                                 @RequestParam(required = false, defaultValue = "0") Integer rankId,
                                 @RequestParam(required = false) String balance,
                                 @RequestParam(required = false) String pointsGt,
                                 @RequestParam(required = false) String pointsLt,
                                 @RequestParam(required = false) String sortField,
                                 @RequestParam(required = false) String sortOrder) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<User> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<User> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            qw.and(w -> w.like("username", k).or().like("mobile", k).or().like("email", k).or().like("nickname", k));
        }
        if (fromTag != null && fromTag > 0) qw.eq("from_tag", fromTag);
        if (rankId != null && rankId > 0) qw.eq("rank_id", rankId);
        if (balance != null && !balance.isEmpty()) {
            try { qw.ge("balance", new BigDecimal(balance)); } catch (Exception ignored) {}
        }
        if (pointsGt != null && !pointsGt.isEmpty()) {
            try { qw.gt("points", Integer.valueOf(pointsGt)); } catch (Exception ignored) {}
        }
        if (pointsLt != null && !pointsLt.isEmpty()) {
            try { qw.lt("points", Integer.valueOf(pointsLt)); } catch (Exception ignored) {}
        }
        String column = sortField == null ? null : SORT_COLUMNS.get(sortField);
        if (column != null) {
            boolean asc = "asc".equalsIgnoreCase(sortOrder) || "ascend".equalsIgnoreCase(sortOrder);
            qw.orderBy(true, asc, column);
        } else {
            qw.orderByDesc("user_id");
        }
        Page<User> res = userMapper.selectPage(page, qw);
        enrich(res.getRecords());
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    /**
     * 详情：对齐原版 UserService::getDetail，携带 is_default=1 的 user_address 关联，
     * 供 Detail.vue 的「基本信息 / 会员资料 / 收货信息 / 资金信息 / 积分信息」五张卡片展示。
     */
    @RequiresPermissions("shop:user:query")
    @GetMapping("/detail")
    public R<User> detail(@RequestParam(defaultValue = "0") Integer id) {
        User user = userMapper.selectById(id);
        if (user == null) return R.fail("会员不存在");
        enrich(List.of(user));
        UserAddress addr = addressMapper.selectOne(new QueryWrapper<UserAddress>()
                .eq("user_id", id).eq("is_default", 1).last("limit 1"));
        if (addr != null) {
            Map<String, Object> address = new LinkedHashMap<>();
            address.put("consignee", addr.getConsignee());
            address.put("mobile", addr.getMobile());
            address.put("email", addr.getEmail());
            address.put("address", addr.getAddress());
            // 原版 UserAddress::$json region_names 输出为数组，前端 Detail.vue 直接 v-for
            address.put("regionNames", parseRegionNames(addr.getRegionNames()));
            user.setUserAddress(address);
        }
        return R.ok(user);
    }

    private static List<String> parseRegionNames(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(json, new TypeReference<List<String>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }

    /** 新增 */
    @RequiresPermissions("shop:user:add")
    @Log(title = "会员管理-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Map<String, Object> body) {
        String username = str(body.get("username"));
        String mobile = str(body.get("mobile"));
        if ((username == null || username.isEmpty()) && (mobile == null || mobile.isEmpty())) {
            return R.fail("用户名或手机号不能为空");
        }
        long exists = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(username != null && !username.isEmpty(), User::getUsername, username)
                .eq(mobile != null && !mobile.isEmpty(), User::getMobile, mobile));
        if (exists > 0) return R.fail("会员已存在");
        User user = new User();
        user.setUsername(username == null || username.isEmpty() ? mobile : username);
        user.setNickname(str(body.get("nickname")));
        user.setMobile(mobile);
        user.setEmail(str(body.get("email")));
        user.setRankId(intOrZero(body.get("rank_id")));
        String pwd = str(body.get("password"));
        user.setPassword(passwordEncoder.encode(pwd == null || pwd.isEmpty() ? "123456" : pwd));
        user.setRegTime(now());
        user.setStatus(1);
        user.setFromTag(4);
        user.setPoints(0);
        user.setBalance(BigDecimal.ZERO);
        user.setFrozenBalance(BigDecimal.ZERO);
        user.setOrderCount(0);
        user.setOrderAmount(BigDecimal.ZERO);
        return R.ok(userMapper.insert(user) > 0);
    }

    /** 编辑 */
    @RequiresPermissions("shop:user:edit")
    @Log(title = "会员管理-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Map<String, Object> body) {
        Integer id = intOrZero(body.get("user_id"));
        User user = userMapper.selectById(id);
        if (user == null) return R.fail("会员不存在");
        User upd = new User();
        upd.setUserId(id);
        if (body.containsKey("mobile")) upd.setMobile(str(body.get("mobile")));
        if (body.containsKey("email")) upd.setEmail(str(body.get("email")));
        if (body.containsKey("nickname")) upd.setNickname(str(body.get("nickname")));
        if (body.containsKey("rank_id")) upd.setRankId(intOrZero(body.get("rank_id")));
        if (body.containsKey("wechat_img")) upd.setWechatImg(str(body.get("wechat_img")));
        String pwd = str(body.get("password"));
        if (pwd != null && !pwd.isEmpty()) upd.setPassword(passwordEncoder.encode(pwd));
        return R.ok(userMapper.updateById(upd) > 0);
    }

    /** 更新字段 */
    @RequiresPermissions("shop:user:edit")
    @Log(title = "会员管理-updateField", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam(defaultValue = "0") Integer id,
                                  @RequestParam String field,
                                  @RequestParam(required = false) String val) {
        if (!List.of("username", "nickname", "status").contains(field)) return R.fail("#field 错误");
        User upd = new User();
        upd.setUserId(id);
        if ("status".equals(field)) {
            upd.setStatus(val == null ? 0 : Integer.valueOf(val));
        } else if ("username".equals(field)) {
            upd.setUsername(val);
        } else {
            upd.setNickname(val);
        }
        return R.ok(userMapper.updateById(upd) > 0);
    }

    /** 删除 */
    @RequiresPermissions("shop:user:remove")
    @Log(title = "会员管理-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(userMapper.deleteById(id) > 0);
    }

    /** 批量操作 */
    @RequiresPermissions("shop:user:remove")
    @Log(title = "会员管理-batch", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam String type,
                            @RequestParam List<Integer> ids,
                            @RequestParam(required = false, defaultValue = "0") Integer rankId) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if ("del".equals(type)) {
            userMapper.deleteBatchIds(ids);
            return R.ok(true);
        }
        if ("setRank".equals(type)) {
            for (Integer id : ids) {
                User upd = new User();
                upd.setUserId(id);
                upd.setRankId(rankId);
                userMapper.updateById(upd);
            }
            return R.ok(true);
        }
        return R.fail("#type 错误");
    }

    /** 搜索会员 */
    @RequiresPermissions("shop:user:list")
    @GetMapping("/search")
    public R<List<Map<String, Object>>> search(@RequestParam(required = false) String keyword) {
        QueryWrapper<User> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            qw.like("username", k).or().like("mobile", k).or().like("email", k);
        }
        List<User> users = userMapper.selectList(qw.last("limit 20"));
        List<Map<String, Object>> out = new ArrayList<>();
        users.forEach(u -> out.add(mapOf("user_id", u.getUserId(), "username", u.getUsername(),
                "mobile", u.getMobile(), "nickname", u.getNickname())));
        return R.ok(out);
    }

    /** 资金明细 */
    @RequiresPermissions("shop:user:query")
    @GetMapping("/userFundDetail")
    public R<Map<String, Object>> fundDetail(@RequestParam(defaultValue = "0") Integer id,
                                             @RequestParam(required = false, defaultValue = "1") Integer page,
                                             @RequestParam(required = false, defaultValue = "15") Integer size,
                                             @RequestParam(name = "from_tag", required = false, defaultValue = "1") Integer fromTag,
                                             @RequestParam(required = false) String keyword,
                                             @RequestParam(name = "sort_field", required = false, defaultValue = "log_id") String sortField,
                                             @RequestParam(name = "sort_order", required = false, defaultValue = "desc") String sortOrder) {
        User user = userMapper.selectById(id);
        if (user == null) return R.fail("会员不存在");
        enrich(List.of(user));
        // 对齐原版 User::userFundDetail：from_tag 1可用资金 2冻结资金 3成长积分 4消费积分
        Set<String> allowed = (fromTag == 3 || fromTag == 4)
                ? Set.of("log_id", "change_time", "points", "change_type", "change_desc")
                : Set.of("log_id", "change_time", "balance", "frozen_balance", "change_type", "change_desc");
        String column = LOG_SORT_COLUMNS.getOrDefault(sortField, "log_id");
        if (!allowed.contains(column)) column = "log_id";
        boolean asc = "asc".equalsIgnoreCase(sortOrder);
        List<?> records;
        long total;
        if (fromTag == 3) {
            QueryWrapper<UserGrowthPointsLog> q = new QueryWrapper<UserGrowthPointsLog>()
                    .eq("user_id", id).orderBy(true, asc, column);
            if (org.springframework.util.StringUtils.hasText(keyword)) q.like("change_desc", keyword);
            Page<UserGrowthPointsLog> rp = growthPointsLogMapper.selectPage(new Page<>(page, size), q);
            records = rp.getRecords();
            total = rp.getTotal();
        } else if (fromTag == 4) {
            QueryWrapper<UserPointsLog> q = new QueryWrapper<UserPointsLog>()
                    .eq("user_id", id).orderBy(true, asc, column);
            if (org.springframework.util.StringUtils.hasText(keyword)) q.like("change_desc", keyword);
            Page<UserPointsLog> rp = pointsLogMapper.selectPage(new Page<>(page, size), q);
            records = rp.getRecords();
            total = rp.getTotal();
        } else {
            QueryWrapper<UserBalanceLog> q = new QueryWrapper<UserBalanceLog>()
                    .eq("user_id", id).orderBy(true, asc, column);
            if (fromTag == 1) q.gt("balance", 0);
            if (fromTag == 2) q.gt("frozen_balance", 0);
            if (org.springframework.util.StringUtils.hasText(keyword)) q.like("change_desc", keyword);
            Page<UserBalanceLog> rp = balanceLogMapper.selectPage(new Page<>(page, size), q);
            records = rp.getRecords();
            total = rp.getTotal();
        }
        return R.ok(mapOf("user", user, "records", records, "total", total));
    }

    /** 资金管理：对齐原版 change_desc / type_balance / type_frozen_balance / type_points / type_growth_points */
    @RequiresPermissions("shop:user:edit")
    @Transactional(rollbackFor = Exception.class)
    @Log(title = "会员管理-fundManagement", businessType = BusinessType.UPDATE)
    @PostMapping("/fundManagement")
    public R<Boolean> fundManagement(@RequestParam(defaultValue = "0") Integer id,
                                     @RequestParam(name = "change_desc", required = false) String changeDesc,
                                     @RequestParam(name = "type_balance", required = false, defaultValue = "1") Integer typeBalance,
                                     @RequestParam(required = false, defaultValue = "0") BigDecimal balance,
                                     @RequestParam(name = "type_frozen_balance", required = false, defaultValue = "1") Integer typeFrozenBalance,
                                     @RequestParam(name = "frozen_balance", required = false, defaultValue = "0") BigDecimal frozenBalance,
                                     @RequestParam(name = "type_points", required = false, defaultValue = "1") Integer typePoints,
                                     @RequestParam(required = false, defaultValue = "0") Integer points,
                                     @RequestParam(name = "type_growth_points", required = false, defaultValue = "1") Integer typeGrowthPoints,
                                     @RequestParam(name = "growth_points", required = false, defaultValue = "0") Integer growthPoints) {
        if (changeDesc == null || changeDesc.trim().isEmpty()) return R.fail("请填写资金变动说明");
        BigDecimal bal = balance == null ? BigDecimal.ZERO : balance;
        BigDecimal fro = frozenBalance == null ? BigDecimal.ZERO : frozenBalance;
        int pts = points == null ? 0 : points;
        int gro = growthPoints == null ? 0 : growthPoints;
        if (bal.compareTo(BigDecimal.ZERO) == 0 && fro.compareTo(BigDecimal.ZERO) == 0 && pts == 0 && gro == 0) {
            return R.fail("没有帐户变动");
        }
        User user = userMapper.selectById(id);
        if (user == null) return R.fail("用户不存在");
        int now = now();
        BigDecimal before = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal frozenBefore = user.getFrozenBalance() == null ? BigDecimal.ZERO : user.getFrozenBalance();
        int pointsBefore = user.getPoints() == null ? 0 : user.getPoints();
        int growthBefore = user.getGrowthPoints() == null ? 0 : user.getGrowthPoints();
        BigDecimal nextBalance = before;
        BigDecimal nextFrozen = frozenBefore;
        int nextPoints = pointsBefore;
        int nextGrowth = growthBefore;

        UserBalanceLog baseLog = new UserBalanceLog();
        baseLog.setUserId(id);
        baseLog.setChangeDesc(changeDesc);
        baseLog.setChangeTime(now);

        if (bal.compareTo(BigDecimal.ZERO) != 0) {
            nextBalance = typeBalance == 1 ? before.add(bal) : before.subtract(bal);
            UserBalanceLog log = copyBalanceLog(baseLog);
            log.setBalance(bal);
            log.setChangeType(typeBalance);
            log.setFrozenBalance(BigDecimal.ZERO);
            log.setBeforeFrozenBalance(frozenBefore);
            log.setAfterFrozenBalance(frozenBefore);
            log.setNewBalance(nextBalance);
            log.setNewFrozenBalance(frozenBefore);
            log.setAfterBalance(nextBalance);
            balanceLogMapper.insert(log);
        }
        if (fro.compareTo(BigDecimal.ZERO) != 0) {
            BigDecimal signed = typeFrozenBalance == 1 ? fro : fro.negate();
            nextFrozen = frozenBefore.add(signed);
            nextBalance = nextBalance.subtract(signed);
            UserBalanceLog log1 = copyBalanceLog(baseLog);
            log1.setFrozenBalance(fro);
            log1.setChangeType(typeFrozenBalance);
            log1.setBeforeFrozenBalance(frozenBefore);
            log1.setAfterFrozenBalance(nextFrozen);
            log1.setNewBalance(nextBalance);
            log1.setNewFrozenBalance(nextFrozen);
            log1.setAfterBalance(nextBalance);
            balanceLogMapper.insert(log1);
            UserBalanceLog log2 = copyBalanceLog(baseLog);
            log2.setBalance(fro);
            log2.setFrozenBalance(BigDecimal.ZERO);
            log2.setChangeType(typeFrozenBalance == 1 ? 2 : 1);
            log2.setBeforeFrozenBalance(nextFrozen);
            log2.setAfterFrozenBalance(nextFrozen);
            log2.setNewBalance(nextBalance);
            log2.setNewFrozenBalance(nextFrozen);
            log2.setAfterBalance(nextBalance);
            balanceLogMapper.insert(log2);
        }
        if (pts != 0) {
            nextPoints = typePoints == 1 ? pointsBefore + pts : pointsBefore - pts;
            UserPointsLog log = new UserPointsLog();
            log.setUserId(id);
            log.setPoints(pts);
            log.setChangeType(typePoints);
            log.setChangeDesc(changeDesc);
            log.setChangeTime(now);
            pointsLogMapper.insert(log);
        }
        if (gro != 0) {
            nextGrowth = typeGrowthPoints == 1 ? growthBefore + gro : growthBefore - gro;
            UserGrowthPointsLog log = new UserGrowthPointsLog();
            log.setUserId(id);
            log.setPoints(gro);
            log.setChangeType(typeGrowthPoints);
            log.setChangeDesc(changeDesc);
            log.setChangeTime(now);
            growthPointsLogMapper.insert(log);
        }
        User upd = new User();
        upd.setUserId(id);
        upd.setBalance(nextBalance);
        upd.setFrozenBalance(nextFrozen);
        upd.setPoints(nextPoints);
        upd.setGrowthPoints(nextGrowth);
        return R.ok(userMapper.updateById(upd) > 0);
    }

    private UserBalanceLog copyBalanceLog(UserBalanceLog base) {
        UserBalanceLog log = new UserBalanceLog();
        log.setUserId(base.getUserId());
        log.setChangeDesc(base.getChangeDesc());
        log.setChangeTime(base.getChangeTime());
        return log;
    }

    private void enrich(List<User> users) {
        for (User u : users) {
            UserRank rank = u.getRankId() == null ? null : userRankMapper.selectById(u.getRankId());
            u.setRankName(rank == null ? "" : rank.getRankName());
            u.setRankLogo(rank == null ? "" : rank.getRankLogo());
            u.setFromTagName(fromTagName(u.getFromTag()));
            // 避免把密码哈希出参给前端
            u.setPassword(null);
        }
    }

    private static String fromTagName(Integer tag) {
        if (tag == null) return "";
        return switch (tag) {
            case 1 -> "微信公众号";
            case 2 -> "微信小程序";
            case 3 -> "H5";
            case 4 -> "PC";
            case 5 -> "APP";
            default -> "";
        };
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }
    private static Integer intOrZero(Object o) {
        if (o == null) return 0;
        try { return Integer.valueOf(o.toString()); } catch (Exception e) { return 0; }
    }
    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
    private static int now() { return (int) (System.currentTimeMillis() / 1000); }
}
