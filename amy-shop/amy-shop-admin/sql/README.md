# amy_shop 数据库基线

## 文件

| 文件 | 说明 |
|---|---|
| `create_table/amy_shop_schema.sql` | Tigshop PHP 官方 `database/pure.sql` 原样拷贝（167 张表，纯结构无数据），作为 `amy_shop` 库结构基线 |
| `test_data/order_test_data.sql` | 订单管理测试数据：10 笔订单（待付款/待发货/已发货/已完成/已取消/已退款/退款中/无效/多店铺待拆单/商家自提），含订单项、金额明细、操作日志、下单会员（101-105，用于展示会员名称）与支付流水（用于展示交易单号/支付方式），可重复执行 |
| `test_data/aftersales_test_data.sql` | 售后管理测试数据：12 笔售后单（ID 2001-2012，覆盖审核中/审核通过/审核拒绝/待寄回/已寄回/已完成/已取消 × 退货退款/换货/维修/其它/仅退款），含 13 条售后商品项（2005 为多商品项）、29 条协商/处理日志、店铺 1 筛选数据；关联订单 1003/1004（需先导入订单测试数据），可重复执行 |
| `init_data/shop_menu.sql` | 商城业务菜单（`sys_menu` 中 2027/2028/2200-2203 等商城及下级菜单），仅业务增量，不改通用框架的 `amy-common-sql` |
| `init_data/shop_role_menu.sql` | 上述商城菜单对超管角色（2、100）的授权（`sys_role_menu`） |

> 表名/字段名保持与 Tigshop PHP 完全一致，Java 实体与 Mapper XML 直接映射，无需字段转换。

## 初始化步骤

```bash
# 1. 建库（若不存在）
mysql -uroot -p -e "CREATE DATABASE IF NOT EXISTS amy_shop DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"

# 2. 导入 167 张表结构
mysql -uroot -p --default-character-set=utf8mb4 amy_shop < sql/create_table/amy_shop_schema.sql

# 3. 可选：导入订单管理测试数据
mysql -uroot -p --default-character-set=utf8mb4 amy_shop < sql/test_data/order_test_data.sql

# 3.1 可选：导入售后管理测试数据（依赖订单测试数据中的订单 1003/1004 与订单项 1004-1006）
mysql -uroot -p --default-character-set=utf8mb4 amy_shop < sql/test_data/aftersales_test_data.sql

# 4. 导入商城业务菜单与角色授权（写入 amy 库的 sys_menu / sys_role_menu）
mysql -uroot -p --default-character-set=utf8mb4 amy < sql/init_data/shop_menu.sql
mysql -uroot -p --default-character-set=utf8mb4 amy < sql/init_data/shop_role_menu.sql
```

## 验证

```bash
# 表数量应为 167
mysql -uroot -p -e "select count(*) from information_schema.tables where table_schema='amy_shop';"
```

## 当前状态

- 2026-12-21 已导入本地 MySQL `amy_shop`：167 张表 ✅
- 包含 P0 样板表 `example`、P1 商品/会员全部表、P2 交易/售后退款全部表
- 只建结构，不含 Tigshop 演示数据；业务初始化数据（如系统配置）后续按需补充
