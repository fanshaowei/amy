<template>
    <view>
        <!-- 生成海报的canvas -->
        <canvas id="myCanvas" class="canvas-content" canvas-id="myCanvas" />
        <tig-popup v-model:show="show" background-color="transparent" position="center" :show-close="false" @close="$emit('update:modelValue', false)">
            <view class="poster-box" @touchmove.stop.prevent @longpress.stop="handleSave">
                <image :src="img" style="height: 100%; width: 100%" />
            </view>
            <view class="canvas-tip">{{ $t("长按可保存海报") }}</view>
        </tig-popup>
        <!-- <view v-show="show" class="my-canvas-box" @touchmove.stop.prevent @click="handleClose">
            <view class="canvas-tip">{{ $t("长按可保存海报") }}</view>
        </view> -->
    </view>
</template>

<script setup lang="ts">
import { getCurrentInstance, onMounted, ref } from "vue";
import { imageFormat } from "@/utils/format";
import { useThemeStore } from "@/store/theme";
import type { ProductItem } from "@/types/product/product";
import { getMiniCode, getQrCode } from "@/api/common";
import { currRoute, getImageInfo } from "@/utils";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const instance = getCurrentInstance();
const props = defineProps<{
    modelValue: boolean;
    productId: number;
    productInfo: ProductItem;
    productPrice: string | number;
}>();

const emit = defineEmits(["update:modelValue"]);

const qrImg = ref("");
const show = ref(false);

/** 海报设计稿尺寸：绘制统一使用设计稿坐标，再按画布宽度等比缩放，避免不同机型裁剪/拉伸 */
const DESIGN_W = 500;
const DESIGN_H = 850;
/** 与样式中的画布/海报容器宽度保持一致（rpx） */
const POSTER_WIDTH_RPX = 550;

interface PosterImageAsset {
    path: string;
    width: number;
    height: number;
    orientation: number;
    rawWidth: number;
    rawHeight: number;
}

onMounted(async () => {
    await __getQrCode();
    await generatePoster();
});

const showError = (message: string) => {
    uni.showToast({
        title: message || t("海报生成失败"),
        icon: "none",
        duration: 2500
    });
};

const __getQrCode = async () => {
    try {
        // #ifdef H5
        const result = await getQrCode(location.href);
        qrImg.value = result;
        // #endif
        // #ifdef MP-WEIXIN
        const page = currRoute();
        const res = await getMiniCode(page ?? "", props.productId);
        qrImg.value = res;
        // #endif
        if (!qrImg.value) {
            throw new Error(t("海报生成失败"));
        }
        uni.showToast({
            title: t("正在生成海报，请稍后"),
            icon: "none",
            duration: 1000
        });
    } catch (error: any) {
        console.error(error);
        showError(error?.message || t("海报生成失败"));
    }
};

/** 读取本地用户信息（兼容对象与 JSON 字符串） */
const getStoredUserInfo = () => {
    const raw = uni.getStorageSync("userInfo");
    if (raw && typeof raw === "object") return raw;
    if (typeof raw === "string" && raw) {
        try {
            return JSON.parse(raw);
        } catch (e) {
            return {};
        }
    }
    return {};
};

/** 预加载图片；失败返回 null 并由调用方跳过绘制，不影响海报其余内容 */
const loadImage = async (src: string): Promise<PosterImageAsset | null> => {
    if (!src) return null;
    try {
        const res = await getImageInfo(src);
        const path = res?.path || src;
        return {
            path,
            width: Number(res?.width) || 0,
            height: Number(res?.height) || 0,
            orientation: 1,
            rawWidth: 0,
            rawHeight: 0
        };
    } catch (error) {
        console.warn("[poster] 图片加载失败", src, error);
        return null;
    }
};

/**
 * 解析 JPEG 的 EXIF Orientation 与原始像素宽高。
 * 部分浏览器/WebView 的 canvas drawImage 不会自动应用 EXIF 旋转（手机竖拍头像会横过来），
 * 这里读取原始字节后按方向手动旋转绘制。
 */
const parseJpegMeta = (buffer: ArrayBuffer): { orientation: number; width: number; height: number } => {
    const result = { orientation: 1, width: 0, height: 0 };
    try {
        const view = new DataView(buffer);
        const len = buffer.byteLength;
        if (len < 4 || view.getUint16(0) !== 0xffd8) return result;
        let offset = 2;
        while (offset + 4 <= len) {
            if (view.getUint8(offset) !== 0xff) {
                offset++;
                continue;
            }
            let marker = view.getUint8(offset + 1);
            while (marker === 0xff && offset + 2 < len) {
                offset++;
                marker = view.getUint8(offset + 1);
            }
            offset += 2;
            // 无长度字段的标记
            if (marker === 0xd8 || marker === 0xd9 || marker === 0x01 || (marker >= 0xd0 && marker <= 0xd7)) {
                continue;
            }
            if (offset + 2 > len) break;
            const size = view.getUint16(offset);
            if (size < 2) break;
            const segStart = offset + 2;
            const segEnd = offset + size;
            if (segEnd > len) break;

            const isSOF = marker >= 0xc0 && marker <= 0xcf && marker !== 0xc4 && marker !== 0xc8 && marker !== 0xcc;
            if (isSOF && result.width === 0 && segStart + 5 <= segEnd) {
                result.height = view.getUint16(segStart + 1);
                result.width = view.getUint16(segStart + 3);
            }
            if (marker === 0xe1 && segStart + 6 <= segEnd) {
                // "Exif\0\0"
                if (view.getUint32(segStart) === 0x45786966 && view.getUint16(segStart + 4) === 0) {
                    const tiff = segStart + 6;
                    if (tiff + 8 <= segEnd) {
                        const little = view.getUint16(tiff) === 0x4949;
                        const ifdOffset = view.getUint32(tiff + 4, little);
                        let p = tiff + ifdOffset;
                        if (p + 2 <= segEnd) {
                            const entries = view.getUint16(p, little);
                            p += 2;
                            for (let i = 0; i < entries && p + 12 <= segEnd; i++, p += 12) {
                                const tag = view.getUint16(p, little);
                                if (tag === 0x0112) {
                                    const value = view.getUint16(p + 8, little);
                                    if (value >= 1 && value <= 8) result.orientation = value;
                                    break;
                                }
                            }
                        }
                    }
                }
            }
            if (marker === 0xda) break; // SOS 之后是图像数据
            offset = segEnd;
        }
    } catch (error) {
        console.warn("[poster] 解析图片 EXIF 失败", error);
    }
    return result;
};

/** 读取图片字节（仅用于解析 EXIF；H5 尽量只取文件头） */
const readImageBytes = async (src: string, localPath: string): Promise<ArrayBuffer | null> => {
    // #ifdef H5
    const urls = [src, localPath].filter(Boolean);
    for (const url of urls) {
        try {
            const res = await fetch(url, { headers: { Range: "bytes=0-262143" } });
            if (res.ok) return await res.arrayBuffer();
        } catch (error) {
            try {
                const res = await fetch(url);
                if (res.ok) return await res.arrayBuffer();
            } catch (e) {
                // ignore
            }
        }
    }
    return null;
    // #endif
    // #ifndef H5
    try {
        return await new Promise<ArrayBuffer | null>((resolve) => {
            uni.getFileSystemManager().readFile({
                filePath: localPath,
                success: (res: any) => resolve(res?.data instanceof ArrayBuffer ? res.data : null),
                fail: () => resolve(null)
            });
        });
    } catch (error) {
        return null;
    }
    // #endif
};

/** 带 EXIF 方向 6 的 2x1 探针图：用于探测当前画布引擎是否会自行应用 EXIF 旋转 */
const ORIENTATION_PROBE =
    "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/4QAiRXhpZgAATU0AKgAAAAgAAQESAAMAAAABAAYAAAAAAAD/2wBDAA0JCgsKCA0LCgsODg0PEyAVExISEyccHhcgLikxMC4pLSwzOko+MzZGNywtQFdBRkxOUlNSMj5aYVpQYEpRUk//2wBDAQ4ODhMREyYVFSZPNS01T09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT09PT0//wAARCAABAAIDASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAAAAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAkM2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKTlJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QAHwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdhcRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hpanN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDhp/8Aj4k/3j/Oiiiv0PD/AMGHovyMK/8AFl6v8z//2Q==";
let autoOrientationPromise: Promise<boolean> | null = null;

/** 当前引擎的 canvas drawImage 是否会自动应用 EXIF 方向 */
const detectAutoOrientation = (): Promise<boolean> => {
    if (autoOrientationPromise) return autoOrientationPromise;
    autoOrientationPromise = new Promise<boolean>((resolve) => {
        // #ifdef H5
        try {
            const image = new Image();
            let settled = false;
            const finish = (value: boolean) => {
                if (settled) return;
                settled = true;
                resolve(value);
            };
            const timer = setTimeout(() => finish(true), 800);
            image.onload = () => {
                clearTimeout(timer);
                try {
                    const canvas = document.createElement("canvas");
                    canvas.width = 2;
                    canvas.height = 2;
                    const ctx = canvas.getContext("2d");
                    if (!ctx) return finish(true);
                    ctx.drawImage(image, 0, 0);
                    // 自动旋转后为 1x2（(0,1) 有像素），未旋转为 2x1（(0,1) 透明）
                    const pixel = ctx.getImageData(0, 1, 1, 1).data;
                    finish(pixel[3] > 0);
                } catch (error) {
                    finish(true);
                }
            };
            image.onerror = () => {
                clearTimeout(timer);
                finish(true);
            };
            image.src = ORIENTATION_PROBE;
        } catch (error) {
            resolve(true);
        }
        // #endif
        // #ifndef H5
        resolve(true);
        // #endif
    });
    return autoOrientationPromise;
};

/** 是否需要由海报自己按 EXIF 旋转图片 */
const shouldRotateManually = async (asset: PosterImageAsset): Promise<boolean> => {
    if (asset.orientation <= 1) return false;
    // #ifdef H5
    return !(await detectAutoOrientation());
    // #endif
    // #ifndef H5
    if (asset.rawWidth && asset.rawHeight && asset.width && asset.height) {
        if (asset.orientation >= 5) {
            // 基础库已应用方向时，宽高会与原始像素互换
            return asset.width === asset.rawWidth && asset.height === asset.rawHeight;
        }
    }
    return true;
    // #endif
};

/** 加载头像：网络图 + EXIF 方向信息 */
const loadAvatarAsset = async (src: string): Promise<PosterImageAsset | null> => {
    if (!src) return null;
    const asset = await loadImage(src);
    if (!asset) return null;
    const buffer = await readImageBytes(src, asset.path);
    if (buffer) {
        const meta = parseJpegMeta(buffer);
        asset.orientation = meta.orientation;
        asset.rawWidth = meta.width;
        asset.rawHeight = meta.height;
    }
    return asset;
};

/** 小程序端把 base64 小程序码写入本地临时文件 */
const prepareQrImage = async (): Promise<string> => {
    const value = qrImg.value;
    if (!value || typeof value !== "string") return "";
    // #ifdef H5
    return value;
    // #endif
    // #ifdef MP-WEIXIN
    const payload = value.startsWith("data:") ? value.slice(value.indexOf(",") + 1) : value;
    return await new Promise<string>((resolve) => {
        const fs = uni.getFileSystemManager();
        const codeimg = wx.env.USER_DATA_PATH + "/" + new Date().getTime() + ".png";
        fs.writeFile({
            filePath: codeimg,
            data: payload,
            encoding: "base64",
            success: () => resolve(codeimg),
            fail: (err) => {
                console.warn("[poster] 小程序码写入失败", err);
                resolve("");
            }
        });
    });
    // #endif
};

/** 粗略估算文字宽度，用于排版（不依赖各端返回不一致的 measureText） */
const estimateTextWidth = (text: string, fontSize: number): number => {
    let width = 0;
    for (const ch of text) {
        const code = ch.charCodeAt(0);
        if (code > 255) width += fontSize;
        else if (ch === "." || ch === "," || ch === ":" || ch === " ") width += fontSize * 0.3;
        else if (ch === "¥" || ch === "￥") width += fontSize * 0.68;
        else width += fontSize * 0.58;
    }
    return width;
};

/** 单行截断 */
const truncateText = (text: string, fontSize: number, maxWidth: number): string => {
    if (estimateTextWidth(text, fontSize) <= maxWidth) return text;
    let output = "";
    for (const ch of text) {
        if (estimateTextWidth(output + ch + "…", fontSize) > maxWidth) break;
        output += ch;
    }
    return output + "…";
};

/** 多行换行，超出 maxLines 时末行加省略号 */
const wrapText = (text: string, fontSize: number, maxWidth: number, maxLines: number): string[] => {
    const chars = Array.from(text.trim());
    const lines: string[] = [];
    let line = "";
    let index = 0;
    while (index < chars.length) {
        const ch = chars[index];
        if (ch === "\n") {
            index++;
            if (line) {
                lines.push(line);
                line = "";
            }
            if (lines.length >= maxLines) break;
            continue;
        }
        if (line && estimateTextWidth(line + ch, fontSize) > maxWidth) {
            lines.push(line);
            line = "";
            if (lines.length >= maxLines) break;
            continue;
        }
        line += ch;
        index++;
    }
    if (lines.length < maxLines && line) {
        lines.push(line);
    }
    if (index < chars.length && lines.length > 0) {
        let last = lines[lines.length - 1];
        while (last && estimateTextWidth(last + "…", fontSize) > maxWidth) {
            last = last.slice(0, -1);
        }
        lines[lines.length - 1] = last + "…";
    }
    return lines;
};

const withAlpha = (color: string, alpha: number): string => {
    const hex = String(color || "").trim();
    const match = /^#([0-9a-f]{3}|[0-9a-f]{6})$/i.exec(hex);
    if (!match) return `rgba(129, 104, 55, ${alpha})`;
    let value = match[1];
    if (value.length === 3) {
        value = value
            .split("")
            .map((c) => c + c)
            .join("");
    }
    const r = parseInt(value.slice(0, 2), 16);
    const g = parseInt(value.slice(2, 4), 16);
    const b = parseInt(value.slice(4, 6), 16);
    return `rgba(${r}, ${g}, ${b}, ${alpha})`;
};

/** 圆角矩形路径 */
const roundedRectPath = (ctx: any, x: number, y: number, w: number, h: number, r: number) => {
    const radius = Math.min(r, w / 2, h / 2);
    ctx.beginPath();
    ctx.moveTo(x + radius, y);
    ctx.lineTo(x + w - radius, y);
    ctx.arc(x + w - radius, y + radius, radius, -Math.PI / 2, 0);
    ctx.lineTo(x + w, y + h - radius);
    ctx.arc(x + w - radius, y + h - radius, radius, 0, Math.PI / 2);
    ctx.lineTo(x + radius, y + h);
    ctx.arc(x + radius, y + h - radius, radius, Math.PI / 2, Math.PI);
    ctx.lineTo(x, y + radius);
    ctx.arc(x + radius, y + radius, radius, Math.PI, Math.PI * 1.5);
    ctx.closePath();
};

/** EXIF orientation 对应的画布变换矩阵（以绘制中心为原点） */
const applyExifTransform = (ctx: any, orientation: number) => {
    switch (orientation) {
        case 2:
            ctx.transform(-1, 0, 0, 1, 0, 0);
            break;
        case 3:
            ctx.transform(-1, 0, 0, -1, 0, 0);
            break;
        case 4:
            ctx.transform(1, 0, 0, -1, 0, 0);
            break;
        case 5:
            ctx.transform(0, 1, 1, 0, 0, 0);
            break;
        case 6:
            ctx.transform(0, 1, -1, 0, 0, 0);
            break;
        case 7:
            ctx.transform(0, -1, -1, 0, 0, 0);
            break;
        case 8:
            ctx.transform(0, -1, 1, 0, 0, 0);
            break;
        default:
            break;
    }
};

interface CoverDrawOptions {
    radius?: number;
    orientation?: number;
    rotate?: boolean;
    sourceWidth?: number;
    sourceHeight?: number;
}

/** 等比裁切填满目标区域（object-fit: cover），支持圆角与 EXIF 方向修正 */
const drawImageCover = (ctx: any, path: string, x: number, y: number, w: number, h: number, options: CoverDrawOptions = {}) => {
    const { radius = 0, orientation = 1, rotate = false, sourceWidth = 0, sourceHeight = 0 } = options;
    const rawW = sourceWidth || w;
    const rawH = sourceHeight || h;
    const swapped = orientation >= 5;
    const uprightW = swapped ? rawH : rawW;
    const uprightH = swapped ? rawW : rawH;
    const ratio = Math.max(w / uprightW, h / uprightH);
    const drawW = rawW * ratio;
    const drawH = rawH * ratio;
    const cx = x + w / 2;
    const cy = y + h / 2;

    ctx.save();
    if (radius > 0) {
        roundedRectPath(ctx, x, y, w, h, radius);
        ctx.clip();
    }
    if (rotate && orientation > 1) {
        ctx.translate(cx, cy);
        applyExifTransform(ctx, orientation);
        ctx.drawImage(path, -drawW / 2, -drawH / 2, drawW, drawH);
    } else {
        ctx.drawImage(path, cx - drawW / 2, cy - drawH / 2, drawW, drawH);
    }
    ctx.restore();
};

// 生成海报
const generatePoster = async () => {
    const themeStore = useThemeStore();
    const context = uni.createCanvasContext("myCanvas", instance);
    try {
        const userInfo = getStoredUserInfo();
        const themeStyle = (themeStore.themeStyle || {}) as Record<string, string>;
        const themeColor = themeStyle["--price"] || themeStyle["--icon"] || themeStyle["--vice-text"] || themeStyle["--general"] || "#816837";

        // 仅在用户有头像时加载；无头像或加载失败时用主题色圆形占位，避免请求不存在的默认头像导致整张海报失败
        const avatarAsset = userInfo.avatar ? await loadAvatarAsset(imageFormat(userInfo.avatar)) : null;
        const avatarRotate = avatarAsset ? await shouldRotateManually(avatarAsset) : false;
        const productAsset = await loadImage(imageFormat(props.productInfo.picOriginal || props.productInfo.picThumb || ""));
        const qrPath = await prepareQrImage();

        const { windowWidth } = uni.getSystemInfoSync();
        const canvasCssWidth = (windowWidth * POSTER_WIDTH_RPX) / 750;
        const scale = canvasCssWidth / DESIGN_W;

        context.save();
        context.scale(scale, scale);

        // 背景
        context.setFillStyle("#ffffff");
        context.fillRect(0, 0, DESIGN_W, DESIGN_H);

        const margin = 32;
        const contentWidth = DESIGN_W - margin * 2;
        const displayName = userInfo.nickname || userInfo.username || t("普通会员");
        const avatarSize = 78;
        const avatarX = margin;
        const avatarY = 32;
        const avatarCx = avatarX + avatarSize / 2;
        const avatarCy = avatarY + avatarSize / 2;

        // 头像（圆形裁切）
        context.save();
        context.beginPath();
        context.arc(avatarCx, avatarCy, avatarSize / 2, 0, 2 * Math.PI);
        context.clip();
        if (avatarAsset?.path) {
            drawImageCover(context, avatarAsset.path, avatarX, avatarY, avatarSize, avatarSize, {
                orientation: avatarAsset.orientation,
                rotate: avatarRotate,
                sourceWidth: avatarAsset.rawWidth || avatarAsset.width,
                sourceHeight: avatarAsset.rawHeight || avatarAsset.height
            });
        } else {
            context.setFillStyle(themeColor);
            context.fillRect(avatarX, avatarY, avatarSize, avatarSize);
            context.setFillStyle("#ffffff");
            context.setFontSize(30);
            context.setTextAlign("center");
            context.fillText((displayName || "U").trim().slice(0, 1).toUpperCase(), avatarCx, avatarCy + 10);
            context.setTextAlign("left");
        }
        context.restore();
        context.beginPath();
        context.arc(avatarCx, avatarCy, avatarSize / 2 - 0.5, 0, 2 * Math.PI);
        context.setLineWidth(1);
        context.setStrokeStyle("rgba(0, 0, 0, 0.06)");
        context.stroke();

        // 昵称 + 分享副标题
        context.setFontSize(23);
        context.setFillStyle("#1f2329");
        context.fillText(truncateText(displayName, 23, 236), avatarX + avatarSize + 16, avatarY + 35);
        context.setFontSize(14);
        context.setFillStyle("#9aa0ab");
        context.fillText(t("的分享"), avatarX + avatarSize + 16, avatarY + 62);

        // 右上角主题标签
        const badgeText = t("好物分享");
        const badgeW = Math.max(78, estimateTextWidth(badgeText, 13) + 26);
        const badgeH = 30;
        const badgeX = margin + contentWidth - badgeW;
        const badgeY = 50;
        roundedRectPath(context, badgeX, badgeY, badgeW, badgeH, badgeH / 2);
        context.setFillStyle(withAlpha(themeColor, 0.1));
        context.fill();
        context.setFontSize(13);
        context.setFillStyle(themeColor);
        context.setTextAlign("center");
        context.fillText(badgeText, badgeX + badgeW / 2, badgeY + 20);
        context.setTextAlign("left");

        // 商品主图
        const imageY = 124;
        const imageSize = contentWidth;
        if (productAsset?.path) {
            drawImageCover(context, productAsset.path, margin, imageY, imageSize, imageSize, {
                radius: 24,
                orientation: 1,
                sourceWidth: productAsset.width,
                sourceHeight: productAsset.height
            });
        } else {
            roundedRectPath(context, margin, imageY, imageSize, imageSize, 24);
            context.setFillStyle(withAlpha(themeColor, 0.08));
            context.fill();
        }
        const imageBottom = imageY + imageSize;

        // 价格
        const rawPrice = String(props.productPrice ?? "").trim();
        const priceNumber = Number(rawPrice.replace(/[^\d.]/g, ""));
        const hasPrice = rawPrice !== "" && Number.isFinite(priceNumber);
        const amountText = hasPrice ? priceNumber.toFixed(2) : rawPrice;
        let priceEndX = margin;
        if (amountText) {
            context.setFontSize(24);
            context.setFillStyle(themeColor);
            context.fillText("¥", margin, imageBottom + 50);
            context.setFontSize(46);
            context.fillText(amountText, margin + 28, imageBottom + 54);
            priceEndX = margin + 28 + estimateTextWidth(amountText, 46);
        }

        // 划线市场价
        const rawMarket = String(props.productInfo?.marketPrice ?? "").trim();
        const marketNumber = Number(rawMarket.replace(/[^\d.]/g, ""));
        const hasMarket = rawMarket !== "" && Number.isFinite(marketNumber) && marketNumber > 0 && (!hasPrice || marketNumber > priceNumber);
        if (hasMarket) {
            const marketText = `¥${marketNumber.toFixed(2)}`;
            const marketWidth = estimateTextWidth(marketText, 18);
            const marketX = priceEndX + 16;
            const priceBaseline = imageBottom + 54;
            if (marketX + marketWidth <= margin + contentWidth) {
                context.setFontSize(18);
                context.setFillStyle("#a8adb5");
                context.fillText(marketText, marketX, priceBaseline);
                context.setLineWidth(1.2);
                context.setStrokeStyle("#b9bec6");
                context.beginPath();
                context.moveTo(marketX - 1, priceBaseline - 6);
                context.lineTo(marketX + marketWidth + 1, priceBaseline - 6);
                context.stroke();
            }
        }

        // 商品名称（最多 2 行）
        const titleLines = wrapText(String(props.productInfo?.productName || ""), 20, contentWidth, 2);
        titleLines.forEach((line, index) => {
            context.setFontSize(20);
            context.setFillStyle("#2b2f36");
            context.fillText(line, margin, imageBottom + 93 + index * 30);
        });

        // 底部二维码信息卡
        const cardY = 704;
        const cardH = 118;
        roundedRectPath(context, margin, cardY, contentWidth, cardH, 20);
        context.setFillStyle(withAlpha(themeColor, 0.07));
        context.fill();
        roundedRectPath(context, margin, cardY, contentWidth, cardH, 20);
        context.setLineWidth(1);
        context.setStrokeStyle(withAlpha(themeColor, 0.12));
        context.stroke();

        const qrSize = 94;
        const qrX = margin + 16;
        const qrY = cardY + (cardH - qrSize) / 2;
        if (qrPath) {
            drawImageCover(context, qrPath, qrX, qrY, qrSize, qrSize, { radius: 10 });
        } else {
            roundedRectPath(context, qrX, qrY, qrSize, qrSize, 10);
            context.setFillStyle("#ffffff");
            context.fill();
        }

        context.setFontSize(17);
        context.setFillStyle("#2b2f36");
        context.fillText(t("长按识别二维码"), margin + 128, cardY + 42);
        context.setFontSize(14);
        context.setFillStyle("#8a9099");
        context.fillText(t("查看商品详情"), margin + 128, cardY + 70);

        context.restore();

        await new Promise<void>((resolve) => {
            context.draw(true, () => resolve());
        });
        saveToImg();
    } catch (error: any) {
        console.error(error);
        showError(error?.message || t("海报生成失败"));
    }
};

const img = ref("");
const saveToImg = () => {
    uni.canvasToTempFilePath(
        {
            // 这里修改保存的图片格式
            fileType: "jpg",
            canvasId: "myCanvas",
            quality: 1,
            success: function (res) {
                img.value = res.tempFilePath;
                show.value = true;
            },
            fail: (err: any) => {
                console.error(err);
                showError(err?.errMsg || t("海报生成失败"));
                show.value = false;
            }
        },
        instance
    );
};

const handleSave = () => {
    // #ifdef APP-PLUS||MP-WEIXIN
    uni.saveImageToPhotosAlbum({
        filePath: img.value,
        success: function () {
            uni.showToast({
                title: t("保存海报成功"),
                icon: "none",
                duration: 1500
            });
            setTimeout(() => {
                emit("update:modelValue", false);
            }, 1500);
        },
        fail: function (err) {
            console.error(err);
            uni.showToast({
                title: t("保存海报失败"),
                icon: "none",
                duration: 3000
            });
        }
    });
    // #endif
};

const handleClose = () => {
    emit("update:modelValue", false);
};
</script>

<style lang="scss" scoped>
.my-canvas-box {
    width: 100vw;
    height: 100vh;
    position: fixed;
    background-color: rgba(0, 0, 0, 0.6);
    z-index: 88;
    top: 0;
    left: 0;
    display: flex;
    flex-direction: column;
    align-items: center;
}

.canvas-tip {
    color: #ffffff;
    font-size: 24rpx;
    margin-top: 30rpx;
    text-align: center;
}

.canvas-content {
    width: 550rpx;
    height: 935rpx;
    background-color: #ffffff;
    position: fixed;
    top: -9999px;
    left: -9999px;
}
.poster-box {
    width: 550rpx;
    height: 935rpx;
    border-radius: 20rpx;
    overflow: hidden;
    background-color: #ffffff;
}
</style>
