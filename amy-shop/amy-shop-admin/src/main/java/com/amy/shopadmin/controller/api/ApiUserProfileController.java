package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.common.ShopTokenService;
import com.amy.shopadmin.domain.entity.*;
import com.amy.shopadmin.mapper.*;
import com.amy.shopadmin.service.IUserService;
import com.amy.shopadmin.service.ShopUploadService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 前台会员中心 - 会员资料/安全/等级/历史/收藏店铺（对齐 Tigshop api/user/user/*）。
 * 会员端响应由 ApiResponseAdvice 转成 {code,message,data} 且 data 递归 camelCase。
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/user/user")
public class ApiUserProfileController {

    private final ShopTokenService tokenService;
    private final UserMapper userMapper;
    private final UserRankMapper userRankMapper;
    private final UserRankConfigMapper userRankConfigMapper;
    private final UserAddressMapper userAddressMapper;
    private final UserCompanyMapper userCompanyMapper;
    private final ProductMapper productMapper;
    private final ProductSkuMapper productSkuMapper;
    private final CollectShopMapper collectShopMapper;
    private final UserBalanceLogMapper userBalanceLogMapper;
    private final UserCouponMapper userCouponMapper;
    private final IUserService userCenterService;
    private final ShopUploadService uploadService;

    private Integer uid(String auth) {
        return tokenService.getUserIdFromHeader(auth);
    }

    /** 会员基础信息 /user/user/detail */
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = userMapper.selectById(userId);
        if (user == null) return R.fail("会员不存在");
        Map<String, Object> d = new HashMap<>();
        d.put("user_id", user.getUserId());
        d.put("username", user.getUsername());
        // 对齐 Tigshop User::getDimUsernameAttr：首字符 + *** + 末字符，用作个人资料页「用户ID」展示
        d.put("dim_username", dimUsername(user.getUsername()));
        d.put("nickname", user.getNickname());
        d.put("avatar", user.getAvatar());
        d.put("mobile", user.getMobile());
        d.put("email", user.getEmail());
        d.put("birthday", user.getBirthday() == null ? null : user.getBirthday().toString());
        d.put("mobile_validated", user.getMobileValidated());
        d.put("email_validated", user.getEmailValidated());
        d.put("points", user.getPoints());
        d.put("growth_points", user.getGrowthPoints());
        // 我的钱包「优惠券」数量：与 /api/user/coupon/list「我的优惠券」总数保持一致（含已使用/已过期/未开始）
        Long couponCount = userCouponMapper.selectCount(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId));
        d.put("coupon", couponCount == null ? 0 : couponCount.intValue());
        d.put("balance", user.getBalance());
        d.put("frozen_balance", user.getFrozenBalance());
        d.put("total_balance", nvl(user.getBalance()) + nvl(user.getFrozenBalance()));
        d.put("rank_id", user.getRankId());
        d.put("is_svip", user.getIsSvip());
        d.put("is_company_auth", user.getIsCompanyAuth());
        d.put("wechat_img", user.getWechatImg());
        UserRank rank = user.getRankId() == null ? null : userRankMapper.selectById(user.getRankId());
        d.put("user_rank", rank == null ? null : mapOf("rank_id", rank.getRankId(), "rank_name", rank.getRankName(),
                "rank_ico", rank.getRankIco(), "rank_logo", rank.getRankLogo()));
        d.put("rank_config", rankConfig());
        d.put("is_bind_wechat", 0);
        d.put("salesman", null);
        d.put("has_shop", null);
        d.put("show_sign", 1);
        return R.ok(d);
    }

    /** 修改个人信息 /user/user/updateInformation */
    @PostMapping("/updateInformation")
    public R<Boolean> updateInformation(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = new User();
        user.setUserId(userId);
        if (body.containsKey("nickname")) user.setNickname(str(body.get("nickname")));
        if (body.containsKey("email")) user.setEmail(str(body.get("email")));
        if (body.containsKey("mobile")) user.setMobile(str(body.get("mobile")));
        if (body.containsKey("wechat_img")) user.setWechatImg(str(body.get("wechat_img")));
        if (body.containsKey("birthday") && str(body.get("birthday")) != null && !str(body.get("birthday")).isEmpty()) {
            try { user.setBirthday(LocalDate.parse(str(body.get("birthday")))); } catch (Exception ignored) {}
        }
        return R.ok(userMapper.updateById(user) > 0);
    }

    /** 修改头像 /user/user/modifyAvatar（multipart file，对齐 PHP User::modifyAvatar） */
    @PostMapping("/modifyAvatar")
    public R<String> modifyAvatar(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestParam(value = "file", required = false) MultipartFile file) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        ShopUploadService.Uploaded uploaded;
        try {
            uploaded = uploadService.upload(file, "gallery");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            return R.fail("图片上传错误！");
        }
        User update = new User();
        update.setUserId(userId);
        update.setAvatar(uploaded.url());
        return userMapper.updateById(update) > 0 ? R.ok("操作成功") : R.fail("操作失败");
    }

    /** 会员端图片上传 /user/user/uploadImg（multipart file，对齐 PHP User::uploadImg） */
    @PostMapping("/uploadImg")
    public R<Map<String, Object>> uploadImg(@RequestHeader(value = "Authorization", required = false) String auth,
                                            @RequestParam(value = "file", required = false) MultipartFile file) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        ShopUploadService.Uploaded uploaded;
        try {
            uploaded = uploadService.upload(file, "pc");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            return R.fail("图片上传错误！");
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("pic_thumb", uploaded.url());
        data.put("pic_url", uploaded.url());
        data.put("pic_name", uploaded.name());
        data.put("storage_url", uploadService.storageUrl());
        return R.ok(data);
    }

    /** 修改密码 /user/user/modifyPassword */
    @PostMapping("/modifyPassword")
    public R<Boolean> modifyPassword(@RequestHeader(value = "Authorization", required = false) String auth,
                                     @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String oldPwd = str(body.get("old_password"));
        String pwd = str(body.get("password"));
        if (pwd == null || pwd.isEmpty()) return R.fail("新密码不能为空");
        User user = userMapper.selectById(userId);
        if (user == null || user.getPassword() == null || !new BCryptPasswordEncoder().matches(oldPwd, user.getPassword())) {
            return R.fail("原密码错误");
        }
        User update = new User();
        update.setUserId(userId);
        update.setPassword(new BCryptPasswordEncoder().encode(pwd));
        return R.ok(userMapper.updateById(update) > 0);
    }

    /** 验证码改密 /user/user/checkModifyPasswordMobileCode */
    @PostMapping("/checkModifyPasswordMobileCode")
    public R<Boolean> checkModifyPasswordMobileCode(@RequestHeader(value = "Authorization", required = false) String auth,
                                                    @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String pwd = str(body.get("password"));
        String code = str(body.get("code"));
        if (pwd == null || pwd.isEmpty()) return R.fail("新密码不能为空");
        User user = userMapper.selectById(userId);
        if (user == null) return R.fail("会员不存在");
        if (!userCenterService.checkVerifyCode(user.getMobile(), code, "modify_password")) {
            return R.fail("验证码错误");
        }
        User update = new User();
        update.setUserId(userId);
        update.setPassword(new BCryptPasswordEncoder().encode(pwd));
        return R.ok(userMapper.updateById(update) > 0);
    }

    /** 注销会员 /user/user/close：原版置 status=0 */
    @PostMapping("/close")
    public R<Boolean> close(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = userMapper.selectById(userId);
        if (user == null) return R.fail("会员不存在");
        User update = new User();
        update.setUserId(userId);
        update.setStatus(0);
        return R.ok(userMapper.updateById(update) > 0);
    }

    /** 手机绑定 /user/user/modifyMobile */
    @PostMapping("/modifyMobile")
    public R<Boolean> modifyMobile(@RequestHeader(value = "Authorization", required = false) String auth,
                                   @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String mobile = str(body.get("mobile"));
        String code = str(body.get("code"));
        if (mobile == null || mobile.isEmpty()) return R.fail("手机号不能为空");
        if (!userCenterService.checkVerifyCode(mobile, code, "modify_mobile")) return R.fail("验证码错误");
        User user = new User();
        user.setUserId(userId);
        user.setMobile(mobile);
        user.setMobileValidated(1);
        return R.ok(userMapper.updateById(user) > 0);
    }

    /** 手机验证 /user/user/mobileValidate */
    @PostMapping("/mobileValidate")
    public R<Boolean> mobileValidate(@RequestHeader(value = "Authorization", required = false) String auth,
                                     @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = userMapper.selectById(userId);
        String code = str(body.get("code"));
        if (user == null) return R.fail("会员不存在");
        return R.ok(userCenterService.checkVerifyCode(user.getMobile(), code, "mobile_validate"));
    }

    /** 邮箱绑定 /user/user/modifyEmail、emailValidateNew */
    @PostMapping({"/modifyEmail", "/emailValidateNew"})
    public R<Boolean> modifyEmail(@RequestHeader(value = "Authorization", required = false) String auth,
                                  @RequestBody Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        String email = str(body.get("email"));
        String code = str(body.get("code"));
        if (email == null || email.isEmpty()) return R.fail("邮箱不能为空");
        if (!userCenterService.checkVerifyCode(email, code, "register_code")) return R.fail("验证码错误");
        User user = new User();
        user.setUserId(userId);
        user.setEmail(email);
        user.setEmailValidated(1);
        return R.ok(userMapper.updateById(user) > 0);
    }

    /** 发送验证码：按 URL 末段映射 event，目标手机/邮箱从 body 取，改动类从会员现有信息取 */
    @PostMapping({"/sendMobileCodeByModifyPassword", "/sendMobileCodeByMobileValidate",
            "/sendMobileCodeByModifyMobile", "/sendEmailCodeByEmailValidate", "/sendEmailCodeByModifyEmail"})
    public R<Boolean> sendCode(@RequestHeader(value = "Authorization", required = false) String auth,
                               @RequestBody(required = false) Map<String, Object> body,
                               RequestMapping reqMapping) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        if (body == null) body = new HashMap<>();
        String path = currentPath(reqMapping);
        String event;
        String target;
        if (path.contains("ModifyPassword")) {
            event = "modify_password";
            User u = userMapper.selectById(userId);
            target = u == null ? null : u.getMobile();
        } else if (path.contains("MobileValidate")) {
            event = "mobile_validate";
            User u = userMapper.selectById(userId);
            target = u == null ? null : u.getMobile();
        } else if (path.contains("ModifyMobile")) {
            event = "modify_mobile";
            target = str(body.get("mobile"));
        } else if (path.contains("EmailValidate")) {
            event = "register_code";
            User u = userMapper.selectById(userId);
            target = u == null ? null : u.getEmail();
        } else {
            event = "register_code";
            target = str(body.get("email"));
        }
        if (target == null || target.isEmpty()) return R.fail("目标手机号或邮箱不能为空");
        String code = String.valueOf((int) ((Math.random() * 900000) + 100000));
        userCenterService.sendVerifyCode(target, code, event);
        return R.ok(true);
    }

    /** 会员等级列表 /user/user/levelList */
    @GetMapping("/levelList")
    public R<Map<String, Object>> levelList() {
        List<UserRank> ranks = userRankMapper.selectList(Wrappers.<UserRank>lambdaQuery()
                .orderByAsc(UserRank::getMinGrowthPoints));
        return R.ok(mapOf("item", ranks, "rank_config", rankConfig(), "grow_config", growConfig()));
    }

    /** 等级权益 /user/user/levelInfo */
    @GetMapping("/levelInfo")
    public R<Object> levelInfo(@RequestParam(required = false, defaultValue = "0") Integer rankId) {
        return R.ok(userRankMapper.selectById(rankId));
    }

    /** 最近浏览 /user/user/historyProduct（对齐 PHP ProductService::getFilterResult：按 history_product_ids 顺序返回 + price） */
    @GetMapping("/historyProduct")
    public R<List<Map<String, Object>>> historyProduct(@RequestHeader(value = "Authorization", required = false) String auth) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = userMapper.selectById(userId);
        List<Integer> ids = parseIds(user == null ? null : user.getHistoryProductIds());
        if (ids.isEmpty()) return R.ok(List.of());
        Map<Integer, Product> byId = new HashMap<>();
        productMapper.selectBatchIds(ids).forEach(p -> byId.put(p.getProductId(), p));
        List<Map<String, Object>> ordered = new ArrayList<>();
        for (Integer id : ids) {
            Product p = byId.get(id);
            if (p == null || (p.getIsDelete() != null && p.getIsDelete() == 1)) continue;
            ordered.add(historyProductView(p));
        }
        return R.ok(ordered);
    }

    /** 浏览记录商品行：字段对齐 PHP ProductService::getFilterResult 输出（含 price 计算价） */
    private Map<String, Object> historyProductView(Product p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categoryId", p.getCategoryId());
        m.put("brandId", p.getBrandId());
        m.put("productTsn", p.getProductTsn());
        m.put("marketPrice", p.getMarketPrice());
        m.put("virtualSales", p.getVirtualSales());
        m.put("shippingTplId", p.getShippingTplId());
        m.put("freeShipping", p.getFreeShipping());
        m.put("productId", p.getProductId());
        m.put("picUrl", p.getPicUrl());
        m.put("picThumb", p.getPicThumb());
        m.put("productName", p.getProductName());
        m.put("checkStatus", p.getCheckStatus());
        m.put("shopId", p.getShopId());
        m.put("suppliersId", p.getSuppliersId());
        m.put("productType", p.getProductType());
        m.put("productSn", p.getProductSn());
        m.put("productPrice", p.getProductPrice());
        m.put("productStatus", p.getProductStatus());
        m.put("isBest", p.getIsBest());
        m.put("isNew", p.getIsNew());
        m.put("isHot", p.getIsHot());
        m.put("productStock", p.getProductStock());
        m.put("sortOrder", p.getSortOrder());
        m.put("isPromote", p.getIsPromote());
        m.put("promotePrice", p.getPromotePrice());
        m.put("price", resolveProductPrice(p));
        m.put("isSeckill", 0);
        return m;
    }

    /** 对齐 PHP：sku 最低价（>0）优先作为展示价 */
    private BigDecimal resolveProductPrice(Product p) {
        if (p == null) return BigDecimal.ZERO;
        if (p.getProductId() != null) {
            List<ProductSku> skus = productSkuMapper.selectList(Wrappers.<ProductSku>lambdaQuery()
                    .eq(ProductSku::getProductId, p.getProductId()));
            BigDecimal min = null;
            for (ProductSku s : skus) {
                if (s.getSkuPrice() != null && s.getSkuPrice().signum() > 0
                        && (min == null || s.getSkuPrice().compareTo(min) < 0)) min = s.getSkuPrice();
            }
            if (min != null) return min;
        }
        return p.getProductPrice() == null ? BigDecimal.ZERO : p.getProductPrice();
    }

    /** 删除最近浏览 /user/user/delHistoryProduct */
    @PostMapping("/delHistoryProduct")
    public R<Boolean> delHistoryProduct(@RequestHeader(value = "Authorization", required = false) String auth,
                                        @RequestBody(required = false) Map<String, Object> body) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        User user = userMapper.selectById(userId);
        List<Integer> keep = parseIds(user == null ? null : user.getHistoryProductIds());
        Set<String> del = new HashSet<>();
        Object idsObj = body == null ? null : body.get("ids");
        if (idsObj instanceof List<?> list) list.forEach(x -> del.add(String.valueOf(x)));
        else if (idsObj != null) del.add(String.valueOf(idsObj));
        keep.removeIf(id -> del.contains(String.valueOf(id)));
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < keep.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(keep.get(i));
        }
        sb.append("]");
        User update = new User();
        update.setUserId(userId);
        update.setHistoryProductIds(sb.toString());
        return R.ok(userMapper.updateById(update) > 0);
    }

    /** 我收藏的店铺 /user/user/collectionShop */
    @GetMapping("/collectionShop")
    public R<Map<String, Object>> collectionShop(@RequestHeader(value = "Authorization", required = false) String auth,
                                                 @RequestParam(required = false, defaultValue = "1") Integer page,
                                                 @RequestParam(required = false, defaultValue = "10") Integer size) {
        Integer userId = uid(auth);
        if (userId == null) return R.fail(401, "请先登录");
        Page<CollectShop> pg =
                new Page<>(page, size);
        Page<CollectShop> res =
                collectShopMapper.selectPage(pg, Wrappers.<CollectShop>lambdaQuery().eq(CollectShop::getUserId, userId));
        return R.ok(mapOf("records", res.getRecords(), "total", res.getTotal()));
    }

    private Object rankConfig() {
        Map<String, Object> out = new HashMap<>();
        userRankConfigMapper.selectList(null).forEach(c -> out.put(c.getCode(), c.getData()));
        return out;
    }

    private Object growConfig() {
        List<UserRankConfig> list = userRankConfigMapper.selectList(Wrappers.<UserRankConfig>lambdaQuery()
                .eq(UserRankConfig::getCode, "grow"));
        return list.isEmpty() ? null : list.get(0).getData();
    }

    /** 当前请求命中的映射路径（多路径映射时用于区分 event） */
    private String currentPath(RequestMapping mapping) {
        try {
            return RequestContextHolder
                    .getRequestAttributes() instanceof ServletRequestAttributes sa
                    ? sa.getRequest().getRequestURI() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static List<Integer> parseIds(String raw) {
        List<Integer> ids = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return ids;
        String s = raw.replace("[", "").replace("]", "").replace("\"", "").trim();
        if (s.isEmpty()) return ids;
        for (String part : s.split(",")) {
            try { ids.add(Integer.valueOf(part.trim())); } catch (Exception ignored) {}
        }
        return ids;
    }

    private static double nvl(BigDecimal b) { return b == null ? 0 : b.doubleValue(); }
    private static String str(Object o) { return o == null ? null : o.toString(); }

    /** 对齐 PHP User::getDimUsernameAttr：首字符 + *** + 末字符 */
    private static String dimUsername(String username) {
        if (username == null || username.isEmpty()) return "";
        if (username.length() == 1) return username + "***" + username;
        return username.substring(0, 1) + "***" + username.substring(username.length() - 1);
    }

    private static Map<String, Object> mapOf(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(String.valueOf(kv[i]), kv[i + 1]);
        return m;
    }
}
