-- 商品详情页「全功能测试商品」数据（product_id = 76）
-- 覆盖详情页全部模块：5 张相册图 + 1 个视频、2 色 × 2 码共 4 个 SKU（含颜色图）、
-- 普通参数、附加属性（加价项）、服务 [1,2,3,5,6,8]、4 个关联商品、
-- 商品专享优惠券 + 满减 + 满折 + 满赠、进行中的限时 8.5 折活动、
-- 8 条评价（5/4/3/2/1 星、标签、晒图、客服回复）、3 条购买咨询（含回复）、图文详情。
-- 可重复执行：先删除固定 ID 数据再插入；活动/优惠券时间使用执行时刻动态计算（30 天有效）。
-- 执行：mysql -uroot -p --default-character-set=utf8mb4 amy_shop < sql/test_data/product_detail_test_data.sql
-- 测试入口：uniapp /pages/product/index?id=76

SET NAMES utf8mb4;
SET @now = UNIX_TIMESTAMP();
SET @p_start = @now - 86400;
SET @p_end = @now + 30 * 86400;

-- ===== 清理旧数据（按固定 ID / product_id=76）=====
DELETE FROM comment WHERE comment_id BETWEEN 7601 AND 7699 OR product_id = 76;
DELETE FROM feedback WHERE id BETWEEN 7601 AND 7699 OR product_id = 76;
DELETE FROM product_related WHERE product_id = 76;
DELETE FROM product_video WHERE id = 7601 OR product_id = 76;
DELETE FROM product_gallery WHERE pic_id BETWEEN 7601 AND 7605 OR product_id = 76;
DELETE FROM product_attributes WHERE attributes_id BETWEEN 7601 AND 7610 OR product_id = 76;
DELETE FROM product_sku WHERE sku_id BETWEEN 7601 AND 7604 OR product_id = 76;
DELETE FROM product_gift WHERE gift_id = 7601;
DELETE FROM product_promotion WHERE promotion_id IN (7601, 7602, 7603);
DELETE FROM time_discount_item WHERE item_id = 7601 OR discount_id = 7601;
DELETE FROM time_discount WHERE discount_id = 7601;
DELETE FROM promotion WHERE promotion_id IN (7601, 7602, 7603, 7604, 7605);
DELETE FROM user_coupon WHERE coupon_id = 7601;
DELETE FROM coupon WHERE coupon_id = 7601;
DELETE FROM product WHERE product_id = 76;

-- ===== 商品主表 =====
INSERT INTO product
(product_id, product_name, product_sn, product_tsn, product_stock, product_price, market_price,
 shipping_tpl_id, product_status, product_type, category_id, brand_id, shop_id, keywords,
 shop_category_id, check_status, check_reason, click_count, product_weight, is_promote,
 is_promote_activity, promote_price, promote_start_date, promote_end_date, seckill_max_num,
 product_brief, product_desc, pic_url, pic_thumb, pic_original, comment_tag, free_shipping,
 integral, add_time, sort_order, store_sort_order, is_delete, is_best, is_new, is_hot,
 last_update, remark, give_integral, rank_integral, suppliers_id, virtual_sales, limit_number,
 product_care, product_related, product_service_ids, is_support_return, is_support_cod,
 product_video, prepay_price, card_group_id, virtual_sample, paid_content, no_shipping,
 fixed_shipping_type, fixed_shipping_fee, vendor_product_id, vendor_id)
VALUES
(76, '【全功能测试】云感羊绒圆领针织衫 秋冬软糯打底毛衣', 'SN000076', '0', 360, 329.00, 899.00,
 0, 1, 1, 23, 1003, 0, '全功能 测试 云感 羊绒 圆领 针织衫 秋冬 软糯 打底 毛衣',
 0, 1, '', 1286, 0.500, 1,
 0, 279.65, @p_start, @p_end, 0,
 '全功能测试商品：多规格、附加属性、限时折扣、满减满折满赠、优惠券、相册视频、图文详情、评价晒图、购买咨询与关联推荐一应俱全。',
 '<p>云感羊绒圆领针织衫，精选羊绒混纺面料，触感软糯亲肤，轻盈保暖，是秋冬衣橱的百搭打底单品。</p><div data-division=1></div><div class="desc-pic-item"><img src="https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg"></div><div data-division=1></div><p>版型：宽松圆领，落肩袖设计，修饰肩颈线条；面料：羊绒混纺，亲肤不扎，细腻软糯；场景：通勤、约会、居家皆可，单穿或内搭都合适。</p><div data-division=1></div><div class="desc-pic-item"><img src="https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg"></div><div data-division=1></div><p>洗涤建议：建议手洗或干洗，水温不超过 30℃，平铺晾干，避免暴晒。</p>',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic400x400.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic400x400.jpeg',
 '', 0,
 0, @now, 999, 999, 0, 1, 1, 1,
 @now, '', -1, -1, 0, 1286, 0,
 '', '[2,3,7,9]', '[1,2,3,5,6,8]', 1, 1,
 '', 0.00, 0, NULL, '', 0,
 2, 0.00, NULL, NULL);

-- ===== 相册（5 张）=====
INSERT INTO product_gallery
(pic_id, product_id, pic_url, pic_desc, pic_thumb, pic_original, pic_large, sort_order)
VALUES
(7601, 76, 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic400x400.jpeg', '',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic400x400.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic400x400.jpeg', 1),
(7602, 76, 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg', '',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg', 2),
(7603, 76, 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg', '',
 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg', 3),
(7604, 76, 'https://oss.tigshop.com/img/item/demo/1680589031phL8nsG1Z44Qz92Cnn!!pic400x400.jpeg', '',
 'https://oss.tigshop.com/img/item/demo/1680589031phL8nsG1Z44Qz92Cnn!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589031zXMWARyUYqpVLJxQ9v!!pic.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589031phL8nsG1Z44Qz92Cnn!!pic800x800.jpeg', 4),
(7605, 76, 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic400x400.jpeg', '',
 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic200x200.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032ClJrctmc8BXu4by14S!!pic.jpeg',
 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic800x800.jpeg', 5);

-- ===== 商品视频（视频排在第一屏，封面取相册图）=====
INSERT INTO product_video (id, video_id, product_id, video_url, video_cover, format)
VALUES (7601, 7601, 76,
 'https://media.w3.org/2010/05/sintel/trailer.mp4',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg', 'mp4');

-- ===== 商品属性：规格(1)、普通参数(0)、附加属性(2) =====
INSERT INTO product_attributes
(attributes_id, product_id, attr_type, attr_name, attr_value, attr_price, attr_color, attr_pic, attr_pic_thumb)
VALUES
(7601, 76, 1, '颜色', '米白', 0.00, '',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg'),
(7602, 76, 1, '颜色', '燕麦灰', 0.00, '',
 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg',
 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg'),
(7603, 76, 1, '尺码', 'M', 0.00, '', '', ''),
(7604, 76, 1, '尺码', 'L', 0.00, '', '', ''),
(7605, 76, 0, '品牌', '云感', 0.00, '', '', ''),
(7606, 76, 0, '材质', '羊绒混纺', 0.00, '', '', ''),
(7607, 76, 0, '适用季节', '秋冬', 0.00, '', '', ''),
(7608, 76, 2, '礼品包装', '标准包装', 0.00, '', '', ''),
(7609, 76, 2, '礼品包装', '礼盒+手写贺卡', 10.00, '', '', ''),
(7610, 76, 2, '增值服务', '延长保修一年', 29.00, '', '', '');

-- ===== SKU（2 色 × 2 码，库存合计 360）=====
INSERT INTO product_sku
(sku_id, product_id, sku_value, sku_data, sku_sn, sku_stock, sku_tsn, sku_price, vendor_product_sku_id)
VALUES
(7601, 76, '颜色:米白|尺码:M', '[{"name": "颜色", "value": "米白"}, {"name": "尺码", "value": "M"}]', 'SN000076-1', 120, '', 329.00, NULL),
(7602, 76, '颜色:米白|尺码:L', '[{"name": "颜色", "value": "米白"}, {"name": "尺码", "value": "L"}]', 'SN000076-2', 100, '', 339.00, NULL),
(7603, 76, '颜色:燕麦灰|尺码:M', '[{"name": "颜色", "value": "燕麦灰"}, {"name": "尺码", "value": "M"}]', 'SN000076-3', 80, '', 349.00, NULL),
(7604, 76, '颜色:燕麦灰|尺码:L', '[{"name": "颜色", "value": "燕麦灰"}, {"name": "尺码", "value": "L"}]', 'SN000076-4', 60, '', 359.00, NULL);

-- ===== 关联商品（product_related + product.product_related）=====
INSERT INTO product_related (product_id, related_product_id) VALUES
(76, 2), (76, 3), (76, 7), (76, 9);

-- ===== 优惠券：全功能测试商品专享券（满 300 减 40）=====
INSERT INTO coupon
(coupon_id, coupon_name, coupon_money, coupon_discount, coupon_desc, coupon_type, send_range,
 send_range_data, min_order_amount, send_start_date, send_end_date, send_type, use_day,
 use_start_date, use_end_date, is_show, is_global, is_new_user, enabled_click_get,
 limit_user_rank, shop_id, is_delete, limit_num, delay_day, send_num, max_order_amount,
 coupon_unit, reduce_type, add_time)
VALUES
(7601, '全功能测试商品专享券 满300减40', 40.00, 10.0, '仅限全功能测试商品使用，满300元立减40元', 1, 3,
 '[76]', 300.00, 0, 0, 1, 0,
 @p_start, @p_end, 1, 0, 0, 1,
 NULL, 0, 0, 2, 0, 1000, 0.00,
 1, 1, @now);

-- ===== 限时折扣 8.5 折（type=6）=====
INSERT INTO time_discount (discount_id, promotion_name, start_time, end_time, shop_id, add_time)
VALUES (7601, '秋冬针织限时8.5折', @p_start, @p_end, 0, @now);

INSERT INTO time_discount_item
(item_id, discount_id, start_time, end_time, product_id, sku_ids, value, discount_type)
VALUES (7601, 7601, @p_start, @p_end, 76, '[7601,7602,7603,7604]', 8.50, 1);

-- ===== 满减 / 满折 / 满赠 规则 =====
INSERT INTO product_promotion
(promotion_id, promotion_name, start_time, end_time, limit_user_rank, `range`, range_data,
 min_order_amount, max_order_amount, promotion_type, promotion_type_data, is_available,
 sort_order, shop_id, rules_type, unit)
VALUES
(7601, '满300减30，满600减80', @p_start, @p_end, '[]', 3, '[76]',
 300.00, 0.00, 1, '[{"min_amount":300,"minAmount":300,"reduce":30},{"min_amount":600,"minAmount":600,"reduce":80}]', 1,
 50, 0, 1, 1),
(7602, '满500享9.5折', @p_start, @p_end, '[]', 3, '[76]',
 500.00, 0.00, 2, '[{"min_amount":500,"minAmount":500,"reduce":9.5}]', 1,
 50, 0, 1, 1),
(7603, '满200送高腰休闲裤', @p_start, @p_end, '[]', 3, '[76]',
 200.00, 0.00, 3, '[{"min_amount":200,"minAmount":200,"gift_id":7601,"giftId":7601,"gift_name":"高腰直筒垂感休闲裤（赠品）","giftName":"高腰直筒垂感休闲裤（赠品）","num":1,"gift_num":1}]', 1,
 50, 0, 1, 1);

-- 满赠赠品（赠品库存 50，商品引用 product_id=7）
INSERT INTO product_gift (gift_id, gift_name, gift_stock, product_id, sku_id, shop_id)
VALUES (7601, '高腰直筒垂感休闲裤（赠品）', 50, 7, 0, 0);

-- ===== 活动主表 promotion（与规则一一对应）=====
INSERT INTO promotion
(promotion_id, promotion_name, start_time, end_time, type, shop_id, relation_id,
 `range`, range_data, sku_ids, is_available, is_delete)
VALUES
(7601, '全功能测试商品专享券 满300减40', @p_start, @p_end, 2, 0, 7601, 3, '[76]', NULL, 1, 0),
(7602, '秋冬针织限时8.5折', @p_start, @p_end, 6, 0, 7601, 3, '[76]', NULL, 1, 0),
(7603, '满300减30，满600减80', @p_start, @p_end, 3, 0, 7601, 3, '[76]', NULL, 1, 0),
(7604, '满500享9.5折', @p_start, @p_end, 4, 0, 7602, 3, '[76]', NULL, 1, 0),
(7605, '满200送高腰休闲裤', @p_start, @p_end, 5, 0, 7603, 3, '[76]', NULL, 1, 0);

-- ===== 商品评价（8 条主评论：5 星×4、4 星×1、3 星×1、2 星×1、1 星×1）=====
INSERT INTO comment
(comment_id, user_id, username, avatar, product_id, order_id, order_item_id, comment_rank,
 content, add_time, status, parent_id, usefull, useless, comment_tag, show_pics,
 is_recommend, is_top, is_showed, is_default, sort_order, shop_id)
VALUES
(7601, 101, '林晓曦', 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg',
 76, 0, 0, 5,
 '羊绒特别软，贴身穿完全不扎，米白色很百搭，降温穿刚好，已经推荐给同事了。',
 @now - 18000, 1, 0, 23, 0,
 '["面料舒适","版型合身","保暖性好"]',
 '[{"picName":"晒图1","picThumb":"https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg","picUrl":"https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg"},{"picName":"晒图2","picThumb":"https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg","picUrl":"https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg"}]',
 1, 1, 1, 0, 50, 0),
(7602, 102, '陈思远', 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg',
 76, 0, 0, 5,
 '给女朋友买的，燕麦灰很高级，尺码标准，包装也很用心，下次还会再来。',
 @now - 90000, 1, 0, 18, 0,
 '["颜色好看","尺码标准","包装精美"]',
 '[{"picName":"晒图1","picThumb":"https://oss.tigshop.com/img/item/demo/1680589031phL8nsG1Z44Qz92Cnn!!pic200x200.jpeg","picUrl":"https://oss.tigshop.com/img/item/demo/1680589031phL8nsG1Z44Qz92Cnn!!pic400x400.jpeg"}]',
 1, 0, 1, 0, 50, 0),
(7603, 103, '周予安', 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic200x200.jpeg',
 76, 0, 0, 4,
 '手感不错，厚度适合春秋，冬天当内搭也可以，性价比还可以。',
 @now - 180000, 1, 0, 7, 0,
 '["面料舒适","厚度适中"]', '[]',
 0, 0, 0, 0, 50, 0),
(7604, 104, '赵晚晴', 'https://oss.tigshop.com/img/item/demo/1680589032A7TBxdHY9MmEKrZFBS!!pic200x200.jpeg',
 76, 0, 0, 4,
 '物流很快，第二天就到了，试穿很合身，颜色和图片基本一致。',
 @now - 270000, 1, 0, 5, 0,
 '["物流很快","版型合身"]',
 '[{"picName":"晒图1","picThumb":"https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg","picUrl":"https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic.jpeg"}]',
 0, 0, 1, 0, 50, 0),
(7605, 105, '孙一诺', 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic200x200.jpeg',
 76, 0, 0, 3,
 '整体还行，颜色比详情页图片略深一点，不影响日常穿着。',
 @now - 360000, 1, 0, 2, 0,
 '["颜色略深"]', '[]',
 0, 0, 0, 0, 50, 0),
(7606, 105, '孙一诺', 'https://oss.tigshop.com/img/item/demo/1680589032KTC5gE52qOuaDBuyZC!!pic200x200.jpeg',
 76, 0, 0, 2,
 '收到后发现袖口有一点线头，联系客服处理还算及时。',
 @now - 450000, 1, 0, 1, 0,
 '["做工一般"]', '[]',
 0, 0, 0, 0, 50, 0),
(7607, 102, '陈思远', 'https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg',
 76, 0, 0, 1,
 '尺码偏小，胖一点建议选大一码，换货流程也比较麻烦。',
 @now - 540000, 1, 0, 0, 0,
 '["尺码偏小"]', '[]',
 0, 0, 0, 0, 50, 0),
(7608, 101, '林晓曦', 'https://oss.tigshop.com/img/gallery/demo/1680231184Wl0qnwVgQW0C7fN86D!!pic200x200.jpeg',
 76, 0, 0, 5,
 '第二次回购了，这次给妈妈也买了一件，燕麦灰很显气质，很满意。',
 @now - 630000, 1, 0, 12, 0,
 '["回购推荐","面料舒适"]',
 '[{"picName":"晒图1","picThumb":"https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic200x200.jpeg","picUrl":"https://oss.tigshop.com/img/gallery/demo/1680167696KGx46hBDi9jhsYfshC!!pic.jpeg"}]',
 1, 0, 1, 0, 50, 0);

-- 客服回复（parent_id 指向主评论，product_id=0 不计入商品评价数）
INSERT INTO comment
(comment_id, user_id, username, avatar, product_id, order_id, order_item_id, comment_rank,
 content, add_time, status, parent_id, usefull, useless, comment_tag, show_pics,
 is_recommend, is_top, is_showed, is_default, sort_order, shop_id)
VALUES
(7701, 0, '云感旗舰店客服', '', 0, 0, 0, 0,
 '感谢您的认可，云感羊绒期待再次为您服务～',
 @now - 14400, 1, 7601, 0, 0, '[]', '[]', 0, 0, 0, 0, 50, 0),
(7702, 0, '云感旗舰店客服', '', 0, 0, 0, 0,
 '您好，燕麦灰为低饱和莫兰迪色系，实物接近图片，建议参考买家秀选择。',
 @now - 86000, 1, 7602, 0, 0, '[]', '[]', 0, 0, 0, 0, 50, 0),
(7703, 0, '云感旗舰店客服', '', 0, 0, 0, 0,
 '非常抱歉给您带来不好的体验，已为您登记补发并安排售后专员跟进。',
 @now - 440000, 1, 7606, 0, 0, '[]', '[]', 0, 0, 0, 0, 50, 0),
(7704, 0, '云感旗舰店客服', '', 0, 0, 0, 0,
 '这款版型偏修身，喜欢宽松效果建议选大一码，支持 7 天无理由退换。',
 @now - 530000, 1, 7607, 0, 0, '[]', '[]', 0, 0, 0, 0, 50, 0);

-- ===== 购买咨询（feedback：type=2 商品咨询）=====
INSERT INTO feedback
(id, parent_id, user_id, username, email, mobile, title, type, status, content, add_time,
 feedback_pics, product_id, order_id, complaint_info, shop_id)
VALUES
(7601, 0, 101, '林晓曦', '', '13800138001', '商品咨询', 2, 1,
 '这件针织衫会起球吗？平时可以机洗吗？',
 @now - 95000, '[]', 76, 0, NULL, 0),
(7602, 0, 102, '陈思远', '', '13900139002', '商品咨询', 2, 0,
 '身高 165cm、体重 50kg，选 M 码还是 L 码合适？',
 @now - 75000, '[]', 76, 0, NULL, 0),
(7603, 0, 107, '13912345678', '', '13912345678', '商品咨询', 2, 1,
 '燕麦灰和米白哪个颜色更显白一些？',
 @now - 55000, '[]', 76, 0, NULL, 0),
(7701, 7601, 0, '云感旗舰店客服', '', '', '', 2, 1,
 '亲，羊绒混纺面料经过抗起球处理，日常穿着不易起球；建议 30℃ 以下手洗或干洗，平铺晾干哦～',
 @now - 90000, '[]', 0, 0, NULL, 0),
(7702, 7603, 0, '云感旗舰店客服', '', '', '', 2, 1,
 '米白色提亮肤色、更清新百搭；燕麦灰偏温柔高级感，两个颜色都很显白，可按日常穿搭选择～',
 @now - 50000, '[]', 0, 0, NULL, 0);
