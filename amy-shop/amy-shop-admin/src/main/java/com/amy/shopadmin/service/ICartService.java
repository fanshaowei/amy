package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.dto.CartAddDTO;
import com.amy.shopadmin.domain.entity.Cart;

import java.util.List;
import java.util.Map;

/** 购物车服务 */
public interface ICartService {

    /** 购物车列表（关联商品/SKU实时价格库存） */
    Map<String, Object> cartList(Integer userId, Boolean isChecked, Integer type, Integer productId);

    /** 购物车商品数量 */
    int cartCount(Integer userId, Boolean isChecked, Integer type);

    /** 加入购物车，返回购物车项 */
    Cart addToCart(Integer userId, CartAddDTO dto);

    /** 更新勾选状态 [{cart_id, is_checked}] */
    boolean updateCheck(Integer userId, List<Map<String, Object>> data);

    /** 更新数量 */
    boolean updateQuantity(Integer userId, Integer cartId, Integer quantity);

    /** 删除购物车项 */
    boolean removeItems(Integer userId, List<Integer> cartIds);

    /** 清空购物车 */
    boolean clear(Integer userId);

    /**
     * 结算页购物车（对齐 PHP CartService::getCartListByStore + buildCartPromotion）：
     * 仅选中项，按店铺分组并计算营销活动。
     *
     * @param userId          会员id
     * @param flowType        订单流程类型（1 普通，其它跳过营销活动）
     * @param useDefaultCoupon 是否默认选择最优优惠券（index=1，update/submit=0）
     * @param useCouponIds    指定使用的优惠券（coupon_id 列表，仅 useDefaultCoupon=false 时生效）
     * @return {carts: [店铺购物车...], total: {金额汇总}}
     */
    Map<String, Object> checkoutCart(Integer userId, Integer flowType, boolean useDefaultCoupon, List<Integer> useCouponIds);

    /** 更新购物车附加属性（extra_attr_ids 逗号分隔的属性id串） */
    boolean updateCartExtra(Integer userId, Integer cartId, String extraAttrIds);

    /** 校验商品限购（下单前校验：超限抛出异常并取消该购物车项勾选） */
    void checkProductLimit(Integer userId, Integer productId, int quantity, int cartId);
}
