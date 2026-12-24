package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserAddress;
import com.baomidou.mybatisplus.spring.service.IService;

import java.util.List;
import java.util.Map;

/** 会员服务 */
public interface IUserService extends IService<User> {

    /** 密码登录：用户名/手机/邮箱 + 密码，返回会员，失败返回null */
    User loginByPassword(String account, String password);

    /** 创建会员账号（调用方已完成验证码/重复校验），返回新会员 */
    User createAccount(String registType, String password, String mobile, String email,
                       Integer referrerUserId, String nickname);

    /** 校验短信/邮箱验证码（开发模式：验证码即固定值或redis值） */
    boolean checkVerifyCode(String target, String code, String event);

    /** 发送/缓存验证码 */
    void sendVerifyCode(String target, String code, String event);

    /** 下一次发送的验证码（开发模式固定 shop.verify-code-dev，未配置则随机 6 位） */
    String nextVerifyCode();

    /** 会员基础资料 */
    Map<String, Object> baseInfo(Integer userId);

    /** 会员中心首页数据 */
    Map<String, Object> memberCenter(Integer userId);

    /** 更新最后登录时间/IP */
    void updateLoginInfo(Integer userId, String ip);

    /** 收货地址列表 */
    List<UserAddress> addressList(Integer userId);

    /** 收货地址详情（校验归属） */
    UserAddress addressDetail(Integer userId, Integer addressId);

    /** 新增/更新地址，返回addressId */
    Integer saveAddress(UserAddress address, Integer userId);

    /** 删除地址（校验归属） */
    boolean deleteAddress(Integer userId, Integer addressId);

    /** 设为选中：先清其他再置选中 */
    boolean setSelectedAddress(Integer userId, Integer addressId);
}
