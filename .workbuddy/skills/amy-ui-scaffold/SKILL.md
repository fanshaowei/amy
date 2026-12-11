---
name: amy-ui-scaffold
description: 基于 amy-common-ui 通用管理后台底座，为一个新业务快速生成可直接编译、运行的管理后台 UI 项目，并放到指定的业务目录下（形如 amy-biz-ylp-spas-project/amy-spas-ui）。当用户要「新业务起一个管理后台 UI」「从 common-ui 复制一份前端」「生成业务管理后台项目」「按指定目录创建 UI 项目」时使用。自动完成复制、品牌替换、依赖安装、build + dev + tsc 验证。
agent_created: true
---

# amy-ui-scaffold —— 新业务管理后台 UI 脚手架

以 `amy-common-ui`（已剥离业务、只保留登录/系统管理/监控/工具底座）为模板，生成全新业务的前端项目，并保证生成即可编译运行。

## 何时使用

用户表达以下意图之一时调用本技能：
- 「新业务要一个管理后台 UI，基于 common-ui 生成」
- 「在 `amy-biz-xxx-project` 下新建一个 `amy-xxx-ui`」
- 「复制一份通用后台，改成 XX 业务的名字」
- 提到新业务目录 + UI 目录名 + 需要能跑起来的后台前端

## 输入参数（向用户确认，或合理推断）

| 参数 | 含义 | 必填 | 默认/说明 |
| --- | --- | --- | --- |
| `--biz-dir` | 业务文件夹名（仓库根目录下），如 `amy-biz-ylp-spas-project` | 是 | 不存在会自动创建；目录名只允许字母数字/短横线/下划线/点 |
| `--ui-name` | UI 项目目录名，如 `amy-spas-ui` | 是 | 同时作为 package.json 的 name |
| `--title` | 业务系统显示名，如 `太阳宫艺术空间管理后台` | 是 | 替换 config.ts / app.tsx / 登录页 / 页脚 / Logo title |
| `--api-target` | 后端网关地址 | 否 | `http://localhost:18080`；写入 config/config.ts 的 proxy target |
| `--dev-port` | 本地 dev 探活端口 | 否 | `8002`（避开 amy-ui 8000 / 8001）；仅验证时使用，之后用户可自由改 |
| `--link-node-modules` | 软链到底座 node_modules 而非复制 | 否 | 默认复制（1.7G，独立可搬走）；磁盘紧张时加此参数，但底座不能删 |
| `--skip-verify` | 跳过 build/dev/tsc 验证 | 否 | 仅调试用，正常不要加 |
| `--repo-root` | 仓库根目录绝对路径 | 否 | 默认从脚本位置自动上溯 4 级 |

> 目标目录已存在时脚本会直接报错退出，绝不覆盖。生成前确认目录名与用户描述一致。

## 执行流程（调用脚本，不要手写复制逻辑）

```bash
bash .workbuddy/skills/amy-ui-scaffold/scaffold.sh \
  --biz-dir <业务目录名> --ui-name <UI目录名> --title "<业务显示名>" \
  [--api-target http://localhost:18080] [--dev-port 8002] [--link-node-modules]
```

脚本自动完成：
1. 校验底座存在、目标不存在；`rsync` 复制底座（排除 `node_modules`/`dist`/`src/.umi*`）。
2. 装依赖：底座有 `node_modules` 时复制（或 `--link-node-modules` 软链）；否则 `npm ci`。
3. 替换品牌：`config/config.ts` 的 `title` 与 proxy `target`、`app.tsx` 的 layout title/alt、登录页标题/alt/页脚、`logo.svg` title、`package.json` name。
4. 移走可能残留的生成物目录（避免重复 build 的 `ENOTEMPTY`）。
5. 验证：`npm run build` → 启动 dev 并 curl 探活 → `tsc --noEmit`，任一失败即报错退出。

## 生成后的业务接入步骤（汇报给用户）

- 后端在 `sys_menu` 建业务菜单与按钮权限并授权；前端侧边栏由 `getRouters` 下发，不在前端写死。
- 在 `src/pages/<业务>/` 加页面（默认导出），在 `src/services/<业务>/` 加接口层。
- 在 `config/config.ts#routes` 注册路由；目录型菜单补一条 `hideInMenu: true` 的父路径重定向子路由。
- 响应类型：系统模块平铺 `TableDataInfo` 用 `RuoYiTableResponse<T>`；业务模块 `R<TableDataInfo>` 用 `WrappedTableResponse<T>`。
- 换品牌只改 `config/config.ts` 的 title、`src/assets/images/logo.png`、登录页标题/页脚（首次生成已替换）。

## 重要注意点

- **不要**用 `npm run install` —— package.json 没有该 script；正确命令是 `npm install` / `npm ci`。
- 生成项目**必须用 `max dev` / `max build`**（脚本外的手工操作也遵守），不要用裸 `umi dev/build`。
- `tsc --noEmit` 依赖 dev/build 生成的 `src/.umi` 类型声明；脚本验证顺序是先 build、再 dev、最后 tsc，不要调整。
- 重复 build 遇到 `ENOTEMPTY: ... src/.umi-production` 时，把 `src/.umi*`/`dist` 移走再 build（脚本已处理生成阶段，后续手工重跑按需处理）。
- 按用户惯例：**只 `git add` 暂存，不 commit**。
- 生成目录名不要与已有业务目录重复；先 `ls` 仓库根目录确认。
