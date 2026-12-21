# 太阳宫艺术空间预约系统 · 功能清单

> 模块：`amy-biz-sun-palace-art-space`（包名 `com.amy.sunpalaceartspace`）
> 由两部分组成：**管理后台（amy-ui `/sunpalaceartspace`）** + **微信小程序（`/mina/app/**`）**。
> 本文按"用户能看到的功能 → 后台规则 → 技术组件"组织，用于后续维护时快速定位。
> 最近整理：2026-12-08

---

## 一、管理后台功能

### 1. 控制台（`sunpalaceartspace:dashboard:query`）

| 功能 | 说明 |
| --- | --- |
| 统计卡片 | 今日预约数、今日预约人数、今日核销数、今日取消数（按预约日期，今日预约且已取消）、今日过期数（按预约日期，今日预约且已过期）、明日预约人数、累计预约人数、今日新增用户、累计用户数 |
| 预约趋势 | 按日期区间（最大 1 个月）返回订单总量 / 总人数 / 核销 / 过期 / 取消五指标，缺失日期自动补零 |
| 用户增长趋势 | 按日期区间（最大 1 个月）返回每日新增用户数，缺失日期补零 |
| 时段满员率 | 指定单日各预约时段的占用率 |

统计口径：所有时间区间在 Java 侧按自然日切成**左闭右开** `[start, end)`，SQL 只做裸列比较，保证索引可用。

### 2. 项目管理（`sunpalaceartspace:project:*`）

| 功能 | 说明 |
| --- | --- |
| 项目列表 / 详情 / 新增 / 修改 / 删除 / 导出 | 软删除（`del_flag`）；新增项目时自动初始化默认"全开放"的预约时段配置 |
| 预约时段配置 | 按"项目 + 时间段"配置是否可预约（休息 / 维护 / 包场）；支持按项目分组查询、新增、修改、删除；时段命中规则：时段起点落在 `[start, end)` |
| 手动添加订单的选项数据 | 返回可选项目及各项目已启用的可预约时段，供线下 / 电话补录使用 |

项目主要参数：预约起止时间、时段时长（秒，默认 1800）、每时段名额、可提前预约天数、当天截止时间 `cut_off_time`、随行人上限、频次上限（3 天 / 月次数 / 月取消次数）、预约须知、封面图等。

#### 预约时段配置的生成规则

**1）什么时候生成**

- **新增项目**：`ProjectsServiceImpl#saveProjects`（`@Transactional`）在 `save()` 成功、`projectId` 回填后调 `initReservationTimeConfig`。
- **编辑项目**：若 `reservationStartTime` / `reservationEndTime` / `reservationIntervalSecond` 任一发生**值变化**（用 `Objects.equals` 比较），先 `hardDeleteByProjectId` 硬删除旧配置，再按新参数重新生成。
- 已有配置时新增流程直接跳过（幂等），不覆盖人工调整结果。
- 注意：编辑时段参数会硬删重建，**人工改过的"不可预约"开关会全部丢失**，需重新设置。

**2）时段怎么切**（`ReservationUtil#extractReservationTimes`）

- 从项目 `reservationStartTime` 起，每 `reservationIntervalSecond / 60` **分钟**取一个起点，直到起点 `< reservationEndTime`；循环上限 21 个起点（`loop > 20` 时 break）。
- **只按整分钟步进**：不足 60 秒的余数被丢弃（例如 1801 秒与 1800 秒都按 30 分钟切）。
- 每条配置是 `[本段起点, 下一段起点)`，**最后一段的结束时间取项目的 `reservationEndTime`**。例：09:00~12:00、间隔 1800 秒 → 生成 6 条：09:00-09:30、09:30-10:00、…、11:30-12:00。
- `end <= start` 的段跳过（表上有 `CHECK (start_time < end_time)` 约束）；起止时间为空或间隔 ≤0 时记 warn 日志并跳过初始化，配置表为空，此时所有时段按项目默认规则开放。
- 初始全部为 `reservation_enabled = 1`（可预约），一次 `insertBatch` 写入；`create_by` 取项目创建人，缺省 `system`。

**3）存储与校验**

- 表 `biz_spas_project_reservation_config`，唯一键 `(project_id, start_time, end_time, del_flag)`（末列带 `del_flag` 是为了兼容软删后重建）；删除前先 `purgeDeleted()` 物理清掉历史软删行，否则第二次软删会撞 1062。
- 增删改校验：时间格式 `HH:mm:ss`（5 位会自动补 `:00`）、结束时间必须晚于开始时间、同一项目同一开始时间不允许重复。

**4）命中与生效范围**

- 配置**不区分日期，每天通用**；命中只看**时段起点**是否落在 `[start, end)`，例如 09:30 的时段会被 09:00-12:00 的配置命中。
- 优先级：**不可预约(0) > 可预约(1) > 无配置（按项目默认时段开放）**；同一时段同时命中多条时关闭优先（安全默认）。
- 实时读配置的链路：下单预检 `SubmitReservationOrderService#reservationPreCheck`、C 端项目详情 `MinaAppService#extractProjectReservationInfo`。
- 放号链路：`ReservationRulesService#release` 放号时读配置，关闭时段写 `status=2` 库存行并删 Redis key。**已放号的存量库存不会因配置修改立即翻转**（原有的 `applyConfigToStock` 已移除），要等下一次放号才体现。

### 3. 预约订单（`sunpalaceartspace:reservationOrder:*`）

| 功能 | 说明 |
| --- | --- |
| 订单列表 / 详情 | 支持多条件查询；列表不返回核销码 |
| 预约总人数 | 按 `guests_num`（本人 + 随行）求和 |
| 导出 Excel | 与列表共用同一套查询条件 |
| 手动补录订单 | 后台为线下 / 电话预约创建订单，来源标记为"手动添加" |
| 修改 / 删除 / 取消 | 取消仅"待核销"状态可操作；删除为软删除 |
| 更新订单状态 | 后台直接改状态（核销 / 过期等） |
| 核销码二维码 | 每次打开二维码弹窗 / 倒计时归零换发新码，返回码 + 有效分钟数；小程序单与手动单走同一逻辑 |
| 随行人身份管理 | `/identity/**`：身份信息列表、导出、详情、新增、修改、删除（软删除） |

### 4. 会员管理（`sunpalaceartspace:reservationUser:*`）

列表 / 详情 / 新增 / 修改 / 删除 / 导出；支持**身份切换**（1 普通用户 / 2 核销员）。核销员与小程序端权限判断相关。

### 5. 小程序样式配置（`system:miniappstyle:edit`）

后台独立菜单维护主题色等配置，存 `sys_config` 的 `spas.mini.style`，与 amy-ui 自身主题（`sys.style.settings`）完全隔离。游客端 `GET /mina/app/style` 只读。

---

## 二、微信小程序功能

### 1. 登录与鉴权

- 微信登录（`POST /mina/app/auth/login`）：`jsCode` 换 `openId`/`sessionKey`，首次登录自动建档；签发 `spasToken`（JWT）。
- 会话策略：JWT `exp` 为 7 天**绝对上限**；实际有效期由 Redis 滑动 TTL 决定（每次请求续 2 小时，闲置 2 小时失效）。
- 手机号获取、`sessionKey` 查询、AccessToken 查询：`/wechat/**`。
- 滑动拼图验证码（aj-captcha）：`/mina/app/captcha/get`、`/check`；提交预约时携带 `captchaVerification` 做一次性校验。
- 头像上传：`POST /mina/app/user/avatar/upload`，库里只存资源 key。
- 受保护接口统一走 `@MinaApiAuth` 切面鉴权；`/mina/app/**` 下的公开接口（首页、公告、样式）在网关白名单内。

### 2. 首页与预约

| 功能 | 说明 |
| --- | --- |
| 首页项目列表 | 展示项目卡片、可预约日期范围 / 时段、剩余名额、拥挤度（充足 / 紧张 / 已满 / 不可预约 / 尚未放号） |
| 项目预约详情 | 预约须知 + 按日期分组的时段号源；已过可预约时间 / 手动关闭的时段也返回，前端置灰 |
| 提交前预检 | 项目存在性、时段是否结束、Redis 余量、手机号格式、会员存在性、时段开放配置、当天截止时间、随行人数与余量、预约频次 |
| 提交预约 | 生成唯一单号 → 落"预约中"订单 → 本地消息表 → 事务提交后发 MQ → 消费者 Lua 原子扣库存并落单 |
| 我的预约记录 | 当前登录会员的订单列表 |
| 预约详情 / 核销码刷新 | 待核销订单返回核销码 + 倒计时；刷新接口校验"本人 + 待核销"后强制换发新码 |
| 取消预约 | 仅本人、仅"待核销"可取消；取消**不回补库存** |
| 核销 | 校验核销码（小程序单）、预约日期须为当天、订单须为待核销 |
| 预约动态 | 展示"最近放号那天"的预约名单，随行人独立成行；手机号脱敏 |

### 3. 会员与随行人

- 个人资料查询 / 修改（含头像）。
- 实名认证：证件格式校验 + 身份证走阿里云实名核验，自动回填性别；同名同证件查重。
- 随行人：新增 / 修改 / 删除 / 列表；仅本人名下、仅 `is_follower=true` 记录可改；修改证件号时重新核验。

### 4. 公告

`GET /mina/app/notice/list`（只返回正常状态，limit 收敛到 1~50）与 `GET /mina/app/notice/{id}`（富文本正文）。数据源为后台 `sys_notice`，只读。

---

## 三、核心业务规则

### 1. 放号（库存）规则

- 每天 6 个时段 × 每时段 20 名（项目可为每天通用配置，无"按日期配置"字段）。
- 分两批：一批每时段 +10（放"第二天"），另一批补足至满 10（放"当天"）；按项目"提前 N 天"循环放号。
- 幂等：库存行有 `batch1Released` / `batch2Released` 标记，定时器重跑或集群多节点不会重复放号；放号全程持分布式锁。
- 命中"不可预约"配置的时段：库中保留一条 `status=2` 的记录（可回答"为什么约不了"），但**不放号、不写 Redis**，并主动删除残留 key。
- 启动时 `StockInitializeRunner` 从 MySQL 重建 Redis 可用库存（只写 `status=1` 的行，清掉其他状态的残留 key）。

### 2. 库存状态机（`biz_spas_reservation_stock.status`）

| 值 | 含义 | 是否进 Redis |
| --- | --- | --- |
| 0 | 已过可预约时间 | 否（删 key） |
| 1 | 正常可预约 | 是（可用 = 已放号 - 已预约） |
| 2 | 手动设置不可预约 | 否（删 key） |

**是否可约最终由 Redis key 是否存在决定**：key 不存在 → 抢号脚本返回 -1（尚未放号 / 不可预约）。库存表状态只作对账与展示。

### 3. 订单状态机

`4 预约中 → 0 待核销 → 1 已核销`，旁支 `2 已过期`、`3 已取消`、`-1 预约失败`。
倒计时核销码仅对"待核销"有效，且**已核销订单不再返回核销码**。

### 4. 预约频次（微信号 + 证件号双维度）

- `reservationFrequencyDays` 天内已预约过 → 拒绝（默认 3 天 1 次）。
- 当月取消次数 ≥ `maxMonthlyCancellationCount` → 当月禁约。
- 当月预约次数 ≥ `maxMonthlyReservationCount` → 次数用尽。
- 计数状态含待核销 / 已核销 / 已过期 / 已取消。

### 5. 时间口径（易踩坑）

- 当天**停止下单**时间：`project.cut_off_time`（如 11:30），过了之后当天所有时段不再接单。
- 当天**从 C 端下线**时间：12:00（第二天放号时刻）。11:30–12:00 仍展示当天，避免"当天没了、明天还没号"的空窗。
- 时段结束判定：起点 + `reservation_interval_second`；未配置时按 30 分钟兜底。09:30–10:00 段在 09:55 提交仍放行。
- 库存过期任务按当前时刻**逐段关闭**，不是每天一次性关掉全天。

### 6. 下单削峰与可靠性

- 下单接口只做校验 + 落"预约中"订单 + 发消息；真正抢号在 MQ 消费者。
- **本地消息表**（`biz_spas_reservation_message`）：发送成功 / 失败状态可追溯；失败消息由补单任务重放（每条最多 1 次）。
- 消息**必须在订单事务提交后发送**，否则消费者可能查不到订单，出现"库存扣了又退、订单卡预约中"。
- 抢号用 Lua 脚本原子完成"查库存 + 防并发重复 + 扣减"，返回 `-1` 未放号 / `0` 已满 / `2` 重复 / 正数成功；`userKey` 仅 600 秒短期防并发，不再做"一人一次"永久标记。
- 单笔订单处理用 Redis 锁串行化（MQ 重投与补单可能撞车）。
- 落单失败回滚 Redis 库存并抛可重试异常；重试通道耗尽后收敛为"预约失败"；超过 30 分钟仍"预约中"的订单由兜底任务收敛。

---

## 四、定时任务（调度在 amy-job）

spas 模块本身**不带 `@Scheduled`**，统一由 `amy-job` 的 Quartz + Feign（`/inner/**`，`@InnerAuth`）触发。

| job_id | 调度 | 入口 | 作用 |
| --- | --- | --- | --- |
| 100 | `0 0 12 * * ?` | `releaseBatch1` | 放号批次 1 |
| 101 | `0 0 0 * * ?` | `releaseBatch2` | 放号批次 2 |
| 102 | `0 0/30 * * * ?` | `updateStockExpire` | 关闭已开始的库存时段 |
| 103 | `0 0/30 * * * ?` | `batchUpdateUnVerifyOrderToExpire` | 待核销订单转已过期 |
| 104 | `0 0/3 * * * ?` | `makeUpReservationOrderFromMq` | 失败消息补单 + 卡单收敛 |

> **待核对**：代码注释（`ReservationRulesService` / `ReservationStockTask`）定义批次 1 应在 12:00 放"第二天"、批次 2 应在 00:00 补"当天"，但 `sys_job` 当前 cron 是批次 1 在 00:00、批次 2 在 12:00，两者相反。修改放号行为前请先确认以哪边为准。

---

## 五、数据表

建表脚本均在 `sql/`，命名 `biz_spas_<表名>.sql`，当前共 7 张表：

| 表 | 用途 |
| --- | --- |
| `biz_spas_projects` | 项目（预约参数） |
| `biz_spas_project_reservation_config` | 项目时段可否预约配置 |
| `biz_spas_reservation_stock` | 库存（时段粒度，放号/预约计数） |
| `biz_spas_reservation_order` | 预约订单 |
| `biz_spas_reservation_user` | 预约会员 |
| `biz_spas_user_identity` | 实名 / 随行人身份 |
| `biz_spas_reservation_message` | MQ 本地消息表 |

补充：`sql/migrate_script/` 下是一次性数据迁移脚本（旧系统数据迁移、会员昵称反转义），不属于建表脚本；小程序样式配置在 `sys_config` 的 `spas.mini.style`，无独立业务表；库中的 `biz_spas_reservation_order_back` / `biz_spas_reservation_user_back*` 是备份表，不纳入本模块脚本管理。

Redis key：`reservation:project:{id}:stock:{yyyyMMddHHmm}`（可用库存）、`reservation:user:done:{userId}`（600s 防并发）、`reservation:order:verify:{orderNum}`（核销码）、`reservation:order:lock:{orderId}`（订单锁）、`spas:lock:release:stock`（放号锁）、`wx:api:token:{token}`（spasToken → openId）。

---

## 六、接口速查

### 管理后台

| 路径 | 说明 |
| --- | --- |
| `/dashboard/**` | 统计卡片、预约 / 用户趋势、时段满员率 |
| `/project/**` | 项目 CRUD / 导出 / 手动建单选项 |
| `/reservationConfig/**` | 时段配置分组查询 / CRUD |
| `/reservation/order/**` | 订单 CRUD / 导出 / 取消 / 核销码 / 状态更新 / 手动建单 |
| `/reservation/user/**` | 会员 CRUD / 导出 / 身份切换 |
| `/identity/**` | 随行人身份 CRUD / 导出 |
| `/mini/style` | 小程序样式保存 |
| `/inner/**` | 内部 Feign 调度接口（放号、过期、补单） |

### 微信小程序

| 路径 | 说明 |
| --- | --- |
| `/mina/app/auth/login` | 微信登录 |
| `/mina/app/captcha/**` | 滑动验证码 |
| `/mina/app/style` | 主题样式（游客可读） |
| `/mina/app/homepage/project` | 首页项目列表 |
| `/mina/app/project/reservation/info/{projectId}` | 项目预约详情 |
| `/mina/app/reservation/submit/pre/check` | 提交前预检 |
| `/mina/app/reservation/submit` | 提交预约 |
| `/mina/app/user/reservation/records` | 我的预约 |
| `/mina/app/reservation/{orderNum}` | 订单详情（含核销码） |
| `/mina/app/reservation/{orderNum}/verify-code` | 刷新核销码 |
| `/mina/app/reservation/cancel/{orderNum}` | 取消预约 |
| `/mina/app/reservation/verify/{orderNum}/{verifyCode}` | 核销 |
| `/mina/app/reservation/next/day/order` | 预约动态 |
| `/mina/app/user/**` | 资料 / 头像 / 实名 / 随行人 |
| `/mina/app/notice/**` | 公告列表 / 详情 |
| `/wechat/**` | 手机号 / sessionKey / accessToken |

---

## 七、维护注意事项

- **软删除**：业务实体统一 `del_flag`，删除是逻辑删除，物理行保留；唯一键里含 `del_flag`。
- **权限**：后台接口 `@RequiresPermissions`，小程序接口 `@MinaApiAuth`；`/mina/app/**` 是网关白名单前缀，**写操作不要放在该前缀下**（另见 `/mini/style` 的设计）。
- **文件地址**：库里只存资源 key，出站不拼域名；展示由前端 `resolveFileSrc` / `resolveRichText` 处理，提交前用 `toStoredKey` / `toStoredHtml` 还原 key。
- **数据脱敏**：C 端手机号在 Service 层显式脱敏，不依赖 `@Sensitive`（该注解只判断后台管理员）。
- **索引**：where 中禁止对索引列套函数（`date(col)` / `DATE_FORMAT`），时间范围用裸列 + 左闭右开。
- **导出**：时间范围与条数保护只加在导出按钮，不能加在查询控件；列表 / 导出 / count 三处条件必须共用同一个 `<sql>` 片段。
- **MQ**：`UnknownContentTypeException` 继承 `RestClientException` 而非 `RestClientResponseException`；外部 HTTP 需显式配超时。
