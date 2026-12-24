# Uniapp（Tigshop-Uniapp）连接本地 Java 后端

## 一、已完成的后端改造

让会员端接口严格对齐 PHP 返回协议，Uniapp 原版代码无需改动：

1. `config/ApiResponseAdvice.java`（新增）
   - 仅作用于 `controller.api` 包（即 `/api/**` 会员端接口），后台 `/shop/**` 及其它服务不受影响。
   - 把 `R` 的 `{code:200, msg, data}` 转成 PHP 的 `{code:0, message, data}`：
     - 成功 `200 → 0`；未登录 `401` 保留；其它失败 `→ 1001`（PHP error 默认值）。
     - `data` 里的下划线 key 递归转小驼峰（如 `show_oauth → showOauth`），与 PHP `camelCase()` 一致。
2. `controller/api/ApiAftersalesController.config()`：按 PHP 返回 `aftersale_type`（仅 1 退货/退款、2 仅退款）与 `aftersale_reason`（5 条售后原因），Advice 再转成前端期望的 `aftersaleType` / `aftersaleReason`。
3. 网关 `amy-gateway-dev.yml`（本地文件 + Nacos 均已更新）：新增 `/api/** → amy-shop-admin` 路由，不 StripPrefix（controller 自带 `/api` 前缀）。**运行中的网关需重启才会加载新路由。**

> 没有改动 common 模块、没有改 `R.java`、没有改其它服务的返回体。

## 二、Uniapp 端配置

项目：`/Users/fantasyfan/Documents/ideaworkspace/open-source-github/Tigshop/view/Tigshop-Uniapp`

请求地址由 `src/utils/request.ts` 拼成：`baseUrl(VITE_API_URL) + VITE_API_PREFIX(/api/) + url`。

### 方式 A：H5 开发（推荐，默认 3000 端口）

新建 `.env.development`（项目当前只有 `.env.production`）：

```
VITE_NODE_ENV = development
VITE_API_URL = http://localhost:18080
VITE_API_PREFIX = /api/
VITE_STATIC_RESOURCE = static/mini
VITE_SOCKET_URL =
VITE_IS_MERCHANT = 0
VITE_IS_PRO = 0
VITE_IS_B2B = 0
VITE_IS_OVERSEAS = 0
VITE_PROXY = 0
```

启动：`npm run dev:h5`，浏览器打开 `http://localhost:3000`。

- 跨域：用 H5 时若浏览器报错，在 `vite.config.ts` 的 `server.proxy` 里加：
  ```ts
  proxy: {
    '/api': {
      target: 'http://localhost:18080',
      changeOrigin: true,
    }
  }
  ```
  此时把 `VITE_API_URL` 留空（用 location.origin），请求 `/api/...` 由 Vite 代理到网关。

### 方式 B：微信小程序 / App 真机

不能用 `localhost`（指向手机自身）。把 `VITE_API_URL` 设为电脑在局域网的 IP：

```
VITE_API_URL = http://192.168.x.x:18080
```

- 小程序：需在微信公众平台配置 request 合法域名（开发阶段可在开发者工具勾选「不校验合法域名」）。
- App：需网络可达，Android 9+ 默认禁 http 明文，需配置 `usesCleartextTraffic`。

### 方式 C：绕过网关直连商城服务

若暂时不想重启网关，`VITE_API_URL` 直接填商城服务端口（如 `http://192.168.x.x:9402`），因为 controller 本身就带 `/api` 前缀，直连同样可用。

## 三、服务与联调前提

- 网关 18080（`/api/**` 新路由需重启生效）、`amy-shop-admin` 9402、Nacos、Redis、MySQL 均需运行。
- 会员端 JWT 密钥：`amy-shop-dev.yml` 中的 `shop.token.secret`（本机为 `amy-shop-jwt-secret-change-me-in-prod`），与 PHP 的 HS256 + `data.appId` 结构一致。
- 登录接口：`POST /api/user/login/signin`，入参 `login_type=password&username=xxx&password=xxx`（或 mobile + mobile_code 等）。
- 请求头：Uniapp 会带 `Authorization: Bearer <token>`、`X-Client-Type`、`Secret`（时间戳 AES 加密）；Java 后端目前不校验 `Secret` / `X-Client-Type`，不影响连接。

## 四、验证结果（临时 9412 实例实测）

- `GET /api/user/aftersales/config` → `{"code":0,"message":null,"data":{"aftersaleType":{...},"aftersaleReason":[...]}}`
- `GET /api/user/login/getQuickLoginSetting` → `{"code":0,"data":{"wechatLogin":0,"showOauth":0}}`
- 未登录 → `{"code":401,"message":"请先登录","data":null}`
- 带会员令牌 `GET /api/user/aftersales/list` → `{"code":0,"data":{"total":0,"records":[]}}`
- 后台接口（`/shop/**`）仍返回 `msg` 字段、`code=200` 体系，未被改写。

## 五、Uniapp 装修配置接口对齐（补充）

以下接口按 PHP 原版 `/api/**` 实现并已用临时实例回归（返回体经 `ApiResponseAdvice` 转 `{code:0,message,data}` 并递归 camelCase）：

- `GET /api/common/config/initConfigSettings`（= `/config/base`）：新增 `previewId/preview_id` 支持；`decoratePageConfig` 取 PC 首页发布版 `data.pageModule`（预览取 `draft_data.pageModule`）；`defaultHeaderStyle` 取 PC 首页发布版 `headerStyle ?? 1`。
- `GET /api/common/config/themeSettings`：返回 `data.themeStyle`（config.themeStyle 原始 JSON 串）。
- `GET /api/common/config/afterSalesService`（新增）：对齐 `Config::afterSalesService()`，返回 `ConfigService::getAllConfig()` 全量配置（int 字段转型），uniapp 用于取 `templateContent`。
- `GET /api/common/config/mobileAreaCode`（新增）：返回 `area_code` 中 `is_available=1` 的区号（`is_default` desc），含 `label="+code"`，对齐区号选择组件。
- `GET /api/home/home/index`：返回 `{decorateId, moduleList, pageModule}`；`catNav` 模块注入 `module.navList`（仅 `is_show=1`，分类/品牌按主键升序去重）；隐藏模块过滤对齐原版。
- `GET /api/home/home/mobileCatNav`：`is_show=1`，按 `mobile_cat_nav_id desc`，含 `imgUrl/childCatInfo/brandInfo`。
- `GET /api/home/home/mobileNav`、`/memberDecorate`：返回 `decorate_discrete` 行（`data` 已解析，内层 key 递归 camelCase），`mobileNav` 供 tabbar 读取 `data.navList`，`memberDecorate` 的 `data` 为数组。
- `GET /api/decorate/discrete/getOpenAdvertising`：按 `decorate_sn=openAdvertising` 取 `data`，无记录返回 `null`。
- `GET /api/home/home/getRecommend`：对齐 `decorateId + moduleIndex + page`（预览取 `draft_data.moduleList`），商品模块按 `productSelectType 1/2/3` 加载 `products.productList`（`moduleIndex` 为时间戳，使用 Long 接收）。
- `GET /api/category/category/all|list|parentTree|hot`：`all/list` 返回嵌套 `children` 分类树（`is_show=1`，仅 `categoryId/categoryName/parentId/categoryPic`）；`parentTree` 返回父级链并带 `catList` 同级分类；`hot` 为 `is_hot=1` 且 `sort_order desc limit 20`。
- `GET /api/product/product/list`：`categoryId` 展开为可见子分类集合；`ids` 严格校验并按传入顺序（FIELD）排序；`introType` 支持 `new/hot/best` 等；每条记录补齐 `price/isSeckill/seckillEndTime/productSku`（对齐 `ProductService::getFilterResult`）。
- 说明：`decorate_discrete.memberDecorate` 的本地/原版种子数据中 `type` 为 `banner_list`，原版 PHP 仅转换 key 不改值，接口按原样返回；uniapp 个人中心装修组件判断 `bannerList`，如需展示可在后台重新保存该装修数据。
