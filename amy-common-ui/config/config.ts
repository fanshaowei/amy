import { defineConfig } from '@umijs/max';

export default defineConfig({
  antd: {},
  access: {},
  initialState: {},
  model: {},
  request: {},
  layout: {},
  // 修复 max build 在压缩阶段报 "Found conflicts in esbuild helpers" 的问题：
  // 多个 chunk 的 esbuild IIFE helper 变量名（Xc/Qc）冲突，开启此选项让 esbuild
  // 在 minify 时对 helper 做 IIFE 包裹，消除冲突。源码编译本身无问题。
  esbuildMinifyIIFE: true,
  hash: true,
  history: { type: 'hash' },
  npmClient: 'npm',
  title: 'Amy 管理后台',
  routes: [
    { path: '/login', layout: false, component: '@/pages/Login' },
    // 移动端装修编辑器（全屏页面，对齐原版 /decorate/index 独立布局；不在菜单中展示）
    { path: '/shop/decorate/editor', layout: false, component: '@/pages/shop/decorate/editor' },
    { path: '/', redirect: '/welcome' },
    { path: '/welcome', name: '首页', icon: 'DashboardOutlined', component: '@/pages/Welcome' },
    {
      path: '/shop',
      name: '商城管理',
      icon: 'ShopOutlined',
      routes: [
        { path: '/shop', redirect: '/shop/goods/product', hideInMenu: true },
        {
          path: '/shop/goods',
          name: '商品管理',
          icon: 'AppstoreOutlined',
          routes: [
            { path: '/shop/goods', redirect: '/shop/goods/product', hideInMenu: true },
            { path: '/shop/goods/product', name: '商品列表', component: '@/pages/shop/goods/product' },
            { path: '/shop/goods/category', name: '商品分类', component: '@/pages/shop/goods/category' },
            { path: '/shop/goods/brand', name: '品牌管理', component: '@/pages/shop/goods/brand' },
            { path: '/shop/goods/group', name: '商品分组', component: '@/pages/shop/goods/group' },
            { path: '/shop/goods/comment', name: '商品评价', component: '@/pages/shop/goods/comment' },
            { path: '/shop/goods/attrTpl', name: '属性模板', component: '@/pages/shop/goods/attrTpl' },
            { path: '/shop/goods/services', name: '商品服务', component: '@/pages/shop/goods/services' }
          ]
        },
        {
          // 严格对齐 Tigshop 原版 router/asyncRoutes/admin/promotion.ts：
          // 营销(5) → 营销管理(promotionOverview) 下只有 优惠券 / 限时秒杀 / 余额充值 三项，
          // authority 表中的满减/满赠/限时折扣/活动赠品/积分商品/积分签到/电子卡券无前端路由，一律不建菜单。
          // 三项菜单均已落地，营销管理重定向到 /shop/promotion/coupon/list。
          path: '/shop/promotion',
          name: '营销管理',
          icon: 'GiftOutlined',
          routes: [
            // 原版 promotion.ts 的营销管理重定向到 /promotion/coupon/list
            { path: '/shop/promotion', redirect: '/shop/promotion/coupon/list', hideInMenu: true },
            { path: '/shop/promotion/coupon/list', name: '优惠券', component: '@/pages/shop/promotion/coupon' },
            { path: '/shop/promotion/seckill/list', name: '限时秒杀', component: '@/pages/shop/promotion/seckill' },
            { path: '/shop/promotion/recharge_setting/list', name: '余额充值', component: '@/pages/shop/promotion/rechargeSetting' }
          ]
        },
        {
          path: '/shop/trade',
          name: '交易管理',
          icon: 'ShoppingCartOutlined',
          routes: [
            { path: '/shop/trade', redirect: '/shop/trade/order', hideInMenu: true },
            { path: '/shop/trade/order', name: '订单管理', component: '@/pages/shop/trade/order' },
            { path: '/shop/trade/orderExport', name: '订单导出', component: '@/pages/shop/trade/orderExport' },
            { path: '/shop/trade/aftersales', name: '售后管理', component: '@/pages/shop/trade/aftersales' }
          ]
        },
        {
          // 与 Tigshop 原版一致：会员(11) → 会员管理(10000422) → 会员列表 / 会员等级 / 会员留言
          // 菜单位置按业务要求放在「交易管理」之后
          path: '/shop/user',
          name: '会员管理',
          icon: 'TeamOutlined',
          routes: [
            { path: '/shop/user', redirect: '/shop/user/userList', hideInMenu: true },
            { path: '/shop/user/userList', name: '会员列表', component: '@/pages/shop/user/userList' },
            { path: '/shop/user/level', name: '会员等级', component: '@/pages/shop/user/level' },
            { path: '/shop/user/feedback', name: '会员留言', component: '@/pages/shop/user/feedback' },
            { path: '/shop/user/messageLog', name: '站内信', component: '@/pages/shop/user/messageLog' },
            // 原版无「等级日志」菜单（仅 user/userRankLog/list 接口），页面与接口保留但不出菜单
            { path: '/shop/user/levelLog', name: '等级日志', component: '@/pages/shop/user/levelLog', hideInMenu: true },
            // 归位前旧链接重定向，避免历史书签 404
            { path: '/shop/user/pointLog', redirect: '/shop/finance/funds/pointLog', hideInMenu: true },
            { path: '/shop/user/certification', redirect: '/shop/certification/list', hideInMenu: true }
          ]
        },
        {
          // 与 Tigshop 原版一致：商城管理 → 库存管理 → 库存日志（与商品管理同级）
          path: '/shop/inventory',
          name: '库存管理',
          icon: 'DatabaseOutlined',
          routes: [
            { path: '/shop/inventory', redirect: '/shop/inventory/inventoryLog', hideInMenu: true },
            { path: '/shop/inventory/inventoryLog', name: '库存日志', component: '@/pages/shop/goods/inventoryLog' }
          ]
        },
        {
          // 与 Tigshop 原版一致：商城管理 → 询价管理 → 商品询价（与商品管理同级）
          path: '/shop/quotation',
          name: '询价管理',
          icon: 'FileSearchOutlined',
          routes: [
            { path: '/shop/quotation', redirect: '/shop/quotation/enquiry', hideInMenu: true },
            { path: '/shop/quotation/enquiry', name: '商品询价', component: '@/pages/shop/goods/quotation/enquiry' }
          ]
        },
        {
          // 与 Tigshop 原版一致：财务(12) → 会员资金管理(10000440) →
          // 资金总览(84) / 提现管理(87) / 充值管理(86) / 积分日志(81)
          path: '/shop/finance',
          name: '账务管理',
          icon: 'WalletOutlined',
          routes: [
            { path: '/shop/finance', redirect: '/shop/finance/funds/accountPanel', hideInMenu: true },
            {
              path: '/shop/finance/funds',
              name: '会员资金管理',
              icon: 'AccountBookOutlined',
              routes: [
                { path: '/shop/finance/funds', redirect: '/shop/finance/funds/accountPanel', hideInMenu: true },
                { path: '/shop/finance/funds/accountPanel', name: '资金总览', component: '@/pages/shop/finance/funds/accountPanel' },
                { path: '/shop/finance/funds/withdrawApply', name: '提现管理', component: '@/pages/shop/finance/funds/withdrawApply' },
                { path: '/shop/finance/funds/rechargeOrder', name: '充值管理', component: '@/pages/shop/finance/funds/rechargeOrder' },
                { path: '/shop/finance/funds/pointLog', name: '积分日志', component: '@/pages/shop/user/pointLog' }
              ]
            }
          ]
        },
        {
          // 与 Tigshop 原版一致：会员(11) → 实名认证(10000423) → 会员认证(10000390)
          path: '/shop/certification',
          name: '实名认证',
          icon: 'SafetyCertificateOutlined',
          routes: [
            { path: '/shop/certification', redirect: '/shop/certification/list', hideInMenu: true },
            { path: '/shop/certification/list', name: '会员认证', component: '@/pages/shop/user/certification' }
          ]
        },
        {
          // 与 Tigshop 原版一致：商城管理 → 装修 → 主题风格 / 移动端装修（分类页）/ 分类导航
          path: '/shop/decorate',
          name: '商城装修',
          icon: 'BgColorsOutlined',
          routes: [
            { path: '/shop/decorate', redirect: '/shop/decorate/page', hideInMenu: true },
            { path: '/shop/decorate/page', name: '页面管理', component: '@/pages/shop/decorate/mobileDecorate/page' },
            { path: '/shop/decorate/mobileNav', name: '主导航栏', component: '@/pages/shop/decorate/mobileDecorate/nav' },
            { path: '/shop/decorate/classify', name: '分类页', component: '@/pages/shop/decorate/mobileDecorate/classify' },
            { path: '/shop/decorate/mobileCatNav', name: '分类导航', component: '@/pages/shop/decorate/mobileCatNav' },
            { path: '/shop/decorate/themeStyle', name: '主题风格', component: '@/pages/shop/decorate/themeStyle' }
          ]
        },
        {
          // 与 Tigshop 原版一致：设置 → 商城设置 → 订单设置（挂在商城管理下）
          path: '/shop/setting',
          name: '商城设置',
          icon: 'SettingOutlined',
          routes: [
            { path: '/shop/setting', redirect: '/shop/setting/config/base-basic', hideInMenu: true },
            {
              // 严格对齐 Tigshop 原版 router/asyncRoutes/admin/setting.ts 的 configManage 前四项
              path: '/shop/setting/config',
              name: '商城设置',
              icon: 'AppstoreOutlined',
              routes: [
                { path: '/shop/setting/config', redirect: '/shop/setting/config/base-basic', hideInMenu: true },
                { path: '/shop/setting/config/base-basic', name: '基础信息', component: '@/pages/setting/config/base' },
                { path: '/shop/setting/config/base-product', name: '商品设置', component: '@/pages/setting/config/product' },
                { path: '/shop/setting/config/base-shopping', name: '交易设置', component: '@/pages/setting/config/shopping' },
                { path: '/shop/setting/config/order', name: '订单设置', component: '@/pages/setting/config/order' }
              ]
            },
            {
              // 与 Tigshop 原版一致：设置 → 配送设置 → 物流公司 / 配送类型 / 运费模板
              path: '/shop/setting/shipping',
              name: '配送设置',
              icon: 'EnvironmentOutlined',
              routes: [
                { path: '/shop/setting/shipping', redirect: '/shop/setting/shipping/logistics', hideInMenu: true },
                { path: '/shop/setting/shipping/logistics', name: '物流公司', component: '@/pages/shop/trade/logistics' },
                { path: '/shop/setting/shipping/shippingType', name: '配送类型', component: '@/pages/shop/trade/shippingType' },
                { path: '/shop/setting/shipping/shippingTpl', name: '运费模板', component: '@/pages/shop/trade/shippingTpl' }
              ]
            },
            {
              // 严格对齐 Tigshop 原版 setting.ts 的 config（系统设置）组，顺序在 配送设置 之后
              path: '/shop/setting/system',
              name: '系统设置',
              icon: 'ControlOutlined',
              routes: [
                { path: '/shop/setting/system', redirect: '/shop/setting/system/global-setting', hideInMenu: true },
                { path: '/shop/setting/system/global-setting', name: '全局设置', component: '@/pages/setting/config/global' },
                { path: '/shop/setting/system/login-setting', name: '登录设置', component: '@/pages/setting/config/login' },
                { path: '/shop/setting/system/payment-setting', name: '支付设置', component: '@/pages/setting/config/payment' }
              ]
            }
          ]
        }
      ]
    },
    // 目录级菜单（只有子路由、本身没有页面组件）必须配重定向：
    // 否则访问父路径时 umi 只渲染空的路由出口 → 白屏，且不会落到 '*' 占位页。
    // 注意 umi 4 会**丢弃**「父路由 + routes」上的 redirect（生成的 route.tsx 里没有），
    // 因此这里按 umi 支持的写法：把「父路径 + redirect」作为第一个子路由（索引路由），
    // 并 hideInMenu 避免在菜单里多出一个同名空项。
    {
      path: '/system',
      name: '系统管理',
      icon: 'SettingOutlined',
      routes: [
        { path: '/system', redirect: '/system/user', hideInMenu: true },
        { path: '/system/user', name: '用户管理', component: '@/pages/System/User' },
        { path: '/system/role', name: '角色管理', component: '@/pages/System/Role' },
        { path: '/system/menu', name: '菜单管理', component: '@/pages/System/Menu' },
        { path: '/system/dept', name: '部门管理', component: '@/pages/System/Dept' },
        { path: '/system/post', name: '岗位管理', component: '@/pages/System/Post' },
        { path: '/system/dict', name: '字典管理', component: '@/pages/System/Dict' },
        { path: '/system/config', name: '参数设置', component: '@/pages/System/Config' },
        { path: '/system/sysstyle', name: '系统样式', component: '@/pages/System/SysStyle' },
        { path: '/system/notice', name: '通知公告', component: '@/pages/System/Notice' },
        {
          path: '/system/log',
          name: '日志管理',
          routes: [
            { path: '/system/log', redirect: '/system/log/operlog', hideInMenu: true },
            { path: '/system/log/operlog', name: '操作日志', component: '@/pages/System/Operlog' },
            { path: '/system/log/logininfor', name: '登录日志', component: '@/pages/System/Logininfor' }
          ]
        }
      ]
    },
    {
      path: '/monitor',
      name: '监控管理',
      icon: 'EyeOutlined',
      routes: [
        { path: '/monitor', redirect: '/monitor/job', hideInMenu: true },
        { path: '/monitor/job', name: '定时任务', component: '@/pages/Monitor/Job' },
        { path: '/monitor/job-log', name: '任务日志', component: '@/pages/Monitor/Job/log', hideInMenu: true },
        { path: '/monitor/operlog', name: '操作日志', component: '@/pages/PagePlaceholder' },
        { path: '/monitor/logininfor', name: '登录日志', component: '@/pages/PagePlaceholder' },
        { path: '/monitor/online', name: '在线用户', component: '@/pages/Monitor/Online' },
        { path: '/monitor/cache', name: '缓存监控', component: '@/pages/PagePlaceholder' },
        { path: '/monitor/druid', name: '数据源', component: '@/pages/PagePlaceholder' },
        { path: '/monitor/server', name: '服务监控', component: '@/pages/PagePlaceholder' }
      ]
    },
    { path: '/system/user/profile', name: '个人中心', hideInMenu: true, component: '@/pages/System/Profile' },
    { path: '/403', layout: false, component: '@/pages/403' },
    { path: '*', component: '@/pages/PagePlaceholder' }
  ],
  proxy: {
    '/api': {
      target: 'http://localhost:18080',
      changeOrigin: true,
      pathRewrite: { '^/api': '' }
    }
  },
  define: {
    API_BASE_URL: process.env.API_BASE_URL || '/api'
  }
});
