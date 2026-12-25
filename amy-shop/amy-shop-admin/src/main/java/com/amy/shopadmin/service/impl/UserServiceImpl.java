package com.amy.shopadmin.service.impl;

import com.amy.common.redis.service.RedisService;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserAddress;
import com.amy.shopadmin.mapper.UserAddressMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.service.IUserService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.Random;

/** 会员服务实现 */
@RequiredArgsConstructor
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    private final UserAddressMapper userAddressMapper;
    private final RedisService redisService;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Value("${shop.verify-code-ttl-seconds:300}")
    private long verifyCodeTtl;

    private static final String CODE_KEY = "shop:verify_code:";
    /** 开发模式：无短信网关时，验证码固定为此值，便于联调 */
    @Value("${shop.verify-code-dev:123456}")
    private String devCode;

    @Override
    public User loginByPassword(String account, String password) {
        if (account == null || account.isEmpty() || password == null || password.isEmpty()) {
            return null;
        }
        User user = getOne(Wrappers.<User>lambdaQuery()
                .eq(User::getUsername, account)
                .or().eq(User::getMobile, account)
                .or().eq(User::getEmail, account));
        if (user == null || user.getPassword() == null) {
            return null;
        }
        // PHP password_hash 生成 $2y$ 前缀，BCryptPasswordEncoder 可验证
        if (!passwordEncoder.matches(password, user.getPassword())) {
            return null;
        }
        if (user.getStatus() != null && user.getStatus() != 1) {
            return null;
        }
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public User createAccount(String registType, String password, String mobile, String email,
                              Integer referrerUserId, String nickname) {
        User user = new User();
        user.setUsername(generateUsername());
        boolean mobileType = !"email".equals(registType);
        String nick = nickname;
        if (nick == null || nick.isEmpty()) {
            nick = mobileType && mobile != null && !mobile.isEmpty()
                    ? mobile : "USER_" + randomCode(8);
        }
        user.setNickname(nick);
        user.setPassword(passwordEncoder.encode(password == null || password.isEmpty() ? randomCode(8) : password));
        user.setRegTime(now());
        user.setStatus(1);
        user.setFromTag(2); // 小程序
        user.setReferrerUserId(referrerUserId == null ? 0 : referrerUserId);
        if (mobileType) {
            user.setMobile(mobile);
            user.setMobileValidated(1);
        } else {
            user.setEmail(email);
            user.setEmailValidated(1);
        }
        save(user);
        return user;
    }

    @Override
    public String nextVerifyCode() {
        if (devCode != null && !devCode.isBlank()) {
            return devCode;
        }
        return randomCode(6);
    }

    @Override
    public boolean checkVerifyCode(String target, String code, String event) {
        if (code == null || code.isEmpty()) {
            return false;
        }
        String cached = redisService.getCacheObject(CODE_KEY + event + ":" + target);
        // 开发模式：无短信网关时，Redis无值则用固定验证码
        String expected = cached != null ? cached : devCode;
        if (expected.equals(code)) {
            redisService.deleteObject(CODE_KEY + event + ":" + target);
            return true;
        }
        return false;
    }

    /** 发送验证码（供 Controller 调用写入 Redis） */
    public void sendVerifyCode(String target, String code, String event) {
        redisService.setCacheObject(CODE_KEY + event + ":" + target, code, verifyCodeTtl, TimeUnit.SECONDS);
    }

    @Override
    public Map<String, Object> baseInfo(Integer userId) {
        User user = getById(userId);
        if (user == null) {
            return null;
        }
        Map<String, Object> info = new HashMap<>();
        info.put("user_id", user.getUserId());
        info.put("username", user.getUsername());
        // 对齐 Tigshop User::getDimUsernameAttr：首字符 + *** + 末字符
        info.put("dim_username", dimUsername(user.getUsername()));
        info.put("nickname", user.getNickname());
        info.put("avatar", user.getAvatar());
        info.put("mobile", user.getMobile());
        info.put("email", user.getEmail());
        info.put("balance", user.getBalance());
        info.put("points", user.getPoints());
        info.put("growth_points", user.getGrowthPoints());
        info.put("rank_id", user.getRankId());
        info.put("is_svip", user.getIsSvip());
        info.put("status", user.getStatus());
        return info;
    }

    @Override
    public Map<String, Object> memberCenter(Integer userId) {
        Map<String, Object> data = baseInfo(userId);
        if (data == null) {
            return null;
        }
        data.put("order_count", getById(userId).getOrderCount());
        data.put("order_amount", getById(userId).getOrderAmount());
        data.put("address_count", userAddressMapper.selectCount(
                Wrappers.<UserAddress>lambdaQuery().eq(UserAddress::getUserId, userId)));
        return data;
    }

    @Override
    public void updateLoginInfo(Integer userId, String ip) {
        User user = new User();
        user.setUserId(userId);
        user.setLastLogin(now());
        user.setLastIp(ip);
        updateById(user);
    }

    @Override
    public List<UserAddress> addressList(Integer userId) {
        return userAddressMapper.selectList(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId)
                .orderByDesc(UserAddress::getIsDefault)
                .orderByDesc(UserAddress::getAddressId));
    }

    @Override
    public UserAddress addressDetail(Integer userId, Integer addressId) {
        UserAddress address = userAddressMapper.selectById(addressId);
        if (address == null || !address.getUserId().equals(userId)) {
            return null;
        }
        return address;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer saveAddress(UserAddress address, Integer userId) {
        address.setUserId(userId);
        if (address.getRegionIds() == null) address.setRegionIds("");
        if (address.getRegionNames() == null) address.setRegionNames("");
        if (address.getAddressId() == null) {
            // 首个地址或标记默认时，清掉其他默认
            if (address.getIsDefault() != null && address.getIsDefault() == 1) {
                clearDefault(userId);
            }
            userAddressMapper.insert(address);
        } else {
            UserAddress exist = addressDetail(userId, address.getAddressId());
            if (exist == null) {
                return null;
            }
            if (address.getIsDefault() != null && address.getIsDefault() == 1) {
                clearDefault(userId);
            }
            userAddressMapper.updateById(address);
        }
        return address.getAddressId();
    }

    @Override
    public boolean deleteAddress(Integer userId, Integer addressId) {
        UserAddress address = addressDetail(userId, addressId);
        if (address == null) {
            return false;
        }
        return userAddressMapper.deleteById(addressId) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setSelectedAddress(Integer userId, Integer addressId) {
        UserAddress address = addressDetail(userId, addressId);
        if (address == null) {
            return false;
        }
        userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                .eq(UserAddress::getUserId, userId)
                .set(UserAddress::getIsSelected, 0));
        UserAddress update = new UserAddress();
        update.setAddressId(addressId);
        update.setIsSelected(1);
        return userAddressMapper.updateById(update) > 0;
    }

    private void clearDefault(Integer userId) {
        userAddressMapper.update(null, Wrappers.<UserAddress>lambdaUpdate()
                .eq(UserAddress::getUserId, userId)
                .set(UserAddress::getIsDefault, 0));
    }

    private String generateUsername() {
        return "U" + System.currentTimeMillis() + randomCode(4);
    }

    private String randomCode(int len) {
        StringBuilder sb = new StringBuilder();
        Random r = new Random();
        for (int i = 0; i < len; i++) {
            sb.append((char) ('0' + r.nextInt(10)));
        }
        return sb.toString();
    }

    private int now() {
        return (int) (System.currentTimeMillis() / 1000);
    }

    /** 对齐 PHP User::getDimUsernameAttr：首字符 + *** + 末字符 */
    private static String dimUsername(String username) {
        if (username == null || username.isEmpty()) return "";
        if (username.length() == 1) return username + "***" + username;
        return username.substring(0, 1) + "***" + username.substring(username.length() - 1);
    }
}
