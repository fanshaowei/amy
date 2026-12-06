/**迁移订单*/
INSERT INTO amy.biz_spas_reservation_order (
    reservation_order_id,
    reservation_num,
    project_id,
    reservation_user_id,
    name,
    phone,
    id_type,
    id_num,
    guests_num,
    reservation_time,
    reservation_status,
    status_msg,
    verify_by,
    verify_time,
    cancel_time,
    comp_users,
    order_source,
    create_time,
    update_time
)
SELECT id,
       ordercode,
       2,
       uid,
       name,
    LEFT(tel, 11),
    card_type,
    id_card,
    num,
    date,
    (CASE status WHEN 1 THEN '0' WHEN 2 THEN '1' WHEN 3 THEN '2' WHEN 4 THEN '3' END) as status,
    (CASE status WHEN 1 THEN '待核销' WHEN 2 THEN '已完成' WHEN 3 THEN '已取消' WHEN 4 THEN '已取消' END) as status_msg,
    (SELECT name FROM ylp_yiyll_cn.tp_user tu WHERE tu.id = tr.off_uid) as name,
    off_time,
    (CASE status WHEN 4 THEN off_time END) as verify_time,
    /* 兼容 5.7：索引展开 + 按 id_card 剔除预约人；电话为空回退到预约人电话 */
    (CASE WHEN tr.reserve_data IS NULL OR tr.reserve_data = '' THEN NULL
    ELSE (
    SELECT CONCAT('[', GROUP_CONCAT(
    JSON_OBJECT('name',
    JSON_UNQUOTE(JSON_EXTRACT(tr.reserve_data, CONCAT('$[', nums.i, '].name'))),
    'idNum',
    JSON_UNQUOTE(JSON_EXTRACT(tr.reserve_data, CONCAT('$[', nums.i, '].id_card'))),
    'phone',
    COALESCE(NULLIF(TRIM(JSON_UNQUOTE(JSON_EXTRACT(tr.reserve_data, CONCAT('$[', nums.i, '].tel')))), ''), LEFT(tr.tel, 11)))
    ORDER BY nums.i SEPARATOR ','), ']')
    FROM (SELECT 0 i UNION ALL SELECT 1 UNION ALL SELECT 2
    UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) nums
    WHERE nums.i < JSON_LENGTH(tr.reserve_data)
    AND LOWER(COALESCE(JSON_UNQUOTE(JSON_EXTRACT(tr.reserve_data, CONCAT('$[', nums.i, '].id_card'))), '')) <> LOWER(tr.id_card)
    )
    END) as reserve_data,
    1,
    FROM_UNIXTIME(create_time),
    FROM_UNIXTIME(update_time)
FROM ylp_yiyll_cn.tp_reserve tr;

select count(1) from biz_spas_reservation_order;//
select count(1) from ylp_yiyll_cn.tp_reserve;//154984
select * from ylp_yiyll_cn.tp_reserve;


/**迁移有订单的用户*/
INSERT INTO amy.biz_spas_reservation_user (
    reservation_user_id,
    nickname,
    name,
    phone,
    avatar_img_url,
    open_id,
    id_num,
    token,
    status,
    type,
    is_verified,
    create_time
)
SELECT tu.id,
       tu.nickname,
       tu.name,
       tu.tel,
       tu.headimgurl,
       tu.openid,
       tu.id_card,
       tu.token,
       CASE tu.status WHEN 2 THEN '0' ELSE '1' END,   /* 源:1正常2拉黑 → 目标:1正常0停用 */
       tu.type,
       0,  /* 源:1否2是 → 目标:0否1是 */
       FROM_UNIXTIME(tu.create_time)
FROM ylp_yiyll_cn.tp_user AS tu
WHERE tu.id IN (SELECT uid FROM ylp_yiyll_cn.tp_reserve)
   OR tu.type = 2
    ON DUPLICATE KEY UPDATE
                         nickname       = VALUES(nickname),
                         name           = VALUES(name),
                         phone          = VALUES(phone),
                         avatar_img_url = VALUES(avatar_img_url),
                         open_id        = VALUES(open_id),
                         id_num         = VALUES(id_num),
                         token          = VALUES(token),
                         status         = VALUES(status),
                         type           = VALUES(type),
                         is_verified    = VALUES(is_verified),
                         create_time    = VALUES(create_time);

/**迁移所有用户*/
INSERT INTO amy.biz_spas_reservation_user (
    reservation_user_id,
    nickname,
    name,
    phone,
    avatar_img_url,
    open_id,
    id_num,
    token,
    status,
    type,
    is_verified,
    create_time
)
SELECT tu.id,
       tu.nickname,
       tu.name,
       tu.tel,
       tu.headimgurl,
       tu.openid,
       tu.id_card,
       tu.token,
       CASE tu.status WHEN 2 THEN '0' ELSE '1' END,   /* 源:1正常2拉黑 → 目标:1正常0停用 */
       tu.type,
       0,
       FROM_UNIXTIME(tu.create_time)
FROM ylp_yiyll_cn.tp_user AS tu
    ON DUPLICATE KEY UPDATE
                         nickname       = VALUES(nickname),
                         name           = VALUES(name),
                         phone          = VALUES(phone),
                         avatar_img_url = VALUES(avatar_img_url),
                         open_id        = VALUES(open_id),
                         id_num         = VALUES(id_num),
                         token          = VALUES(token),
                         status         = VALUES(status),
                         type           = VALUES(type),
                         is_verified    = VALUES(is_verified),
                         create_time    = VALUES(create_time);


