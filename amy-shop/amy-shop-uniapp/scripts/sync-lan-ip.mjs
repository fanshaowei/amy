#!/usr/bin/env node
/**
 * 自动探测本机局域网 IP，并写入 .env.development.local
 *
 * 背景：微信小程序在手机真机上运行时，127.0.0.1 / localhost 指向「手机自己」，
 * 而非开发电脑。真机联调必须使用电脑的局域网 IP，否则所有接口 fail → 首页白屏。
 * 路由器的 DHCP 可能重新分配 IP，所以这里提供一键重新探测的脚本。
 *
 * 用法：node scripts/sync-lan-ip.mjs [网关端口]
 */

import { networkInterfaces } from "node:os";
import { readFileSync, writeFileSync, existsSync } from "node:fs";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = dirname(fileURLToPath(import.meta.url));
const ROOT = resolve(__dirname, "..");

const PORT = process.argv[2] || "18080";

// 优先取 192.168.x.x / 10.x.x.x / 172.16-31.x.x 这类私有网段地址
function detectLanIp() {
    const nets = networkInterfaces();
    const candidates = [];
    for (const [name, addrs] of Object.entries(nets)) {
        if (!addrs) continue;
        for (const addr of addrs) {
            if (addr.family !== "IPv4" || addr.internal) continue;
            const ip = addr.address;
            const isPrivate = /^192\.168\./.test(ip) || /^10\./.test(ip) || /^172\.(1[6-9]|2\d|3[01])\./.test(ip);
            candidates.push({ ip, name, isPrivate });
        }
    }
    if (!candidates.length) return null;
    // 私有网段优先
    candidates.sort((a, b) => (b.isPrivate ? 1 : 0) - (a.isPrivate ? 1 : 0));
    return candidates[0];
}

const detected = detectLanIp();
if (!detected) {
    console.error("✖ 未检测到可用的局域网 IPv4 地址，请检查网络连接");
    process.exit(1);
}

const apiUrl = `http://${detected.ip}:${PORT}`;
const target = resolve(ROOT, ".env.development.local");

const content = [
    "# 本文件由 scripts/sync-lan-ip.mjs 自动生成，请勿手动编辑",
    "# 供微信小程序真机联调使用：真机上的 127.0.0.1 指向手机本身，必须用电脑局域网 IP",
    `VITE_API_URL = ${apiUrl}`,
    ""
].join("\n");

writeFileSync(target, content, "utf-8");

console.log(`✔ 已写入 ${target}`);
console.log(`  局域网 IP : ${detected.ip}  (网卡 ${detected.name})`);
console.log(`  API 地址  : ${apiUrl}`);
console.log("");
console.log("  接下来：重新编译小程序（npm run dev:mp-weixin），再在开发者工具点「预览」");
console.log("  注意：手机必须与电脑处于同一 WiFi；换网络后重新执行 node scripts/sync-lan-ip.mjs");
