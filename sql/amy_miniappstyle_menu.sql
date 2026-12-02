-- ----------------------------
-- 初始化-小程序样式菜单（挂在「系统管理」目录下，与「系统样式」平级）
-- 功能：amy-ui 新增「小程序样式设置」页，配置小程序主色 / 渐变色 / 导航栏 / tabBar 选中色，
--       并带手机效果实时预览。配置持久化于 sys_config（config_key = spas.mini.style），
--       与系统样式 sys.style.settings 完全隔离。
-- 说明：admin 角色在 SysMenuServiceImpl.getRouters 中会被特殊放行返回全部菜单，
--       因此超级管理员无需额外关联 sys_role_menu 即可看到本菜单；
--       其余角色如需看到，请在「角色管理」里分配 menu_id = 2025 及按钮 2026。
-- ----------------------------
insert into sys_menu values('2025', '小程序样式', '1', '12', 'miniappstyle', 'system/miniappstyle/index', '', '', 1, 0, 'C', '0', '0', 'system:miniappstyle:list', 'MobileOutlined', 'admin', sysdate(), '', null, '小程序主题样式配置菜单');
-- 按钮权限（保存配置）
insert into sys_menu values('2026', '小程序样式修改', '2025', '1', '', '', '', '', 1, 0, 'F', '0', '0', 'system:miniappstyle:edit', '#', 'admin', sysdate(), '', null, '');
