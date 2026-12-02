-- 小程序主题配置（独立参数键，不触碰 amy-ui 使用的 sys.style.settings）
-- 后台「小程序样式」页面可直接改 5 个颜色；cardBackground 是主题色源，
-- 小程序端按色相派生浅色磨砂卡片的淡染/高光/投影/强调色。
-- 默认值为「薄荷·晨雾」浅色磨砂预设。重复执行不会插入重复记录；非法色值后端回退到内建默认值。
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '小程序主题样式', 'spas.mini.style',
       '{"primary":"#B8E6D5","primaryLight":"#5FB89A","navBackground":"#EAF3EE","tabSelectedColor":"#2E7D63","cardBackground":"#5FB89A"}',
       'Y', 'admin', NOW(), '小程序主题：主色/浅主色/导航栏底色/tabBar选中色/主题色源'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'spas.mini.style');

-- 已存在配置的升级：补上 cardBackground 字段（保留用户已配置的其它颜色）
UPDATE sys_config
SET config_value = JSON_SET(config_value, '$.cardBackground', '#5FB89A')
WHERE config_key = 'spas.mini.style'
  AND JSON_EXTRACT(config_value, '$.cardBackground') IS NULL;
