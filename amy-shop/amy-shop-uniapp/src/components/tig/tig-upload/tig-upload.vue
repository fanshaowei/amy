<template>
    <view style="height: inherit; width: inherit" @click="handleChoose">
        <slot />
    </view>
</template>

<script setup lang="ts">
import { ref } from "vue";
import { getSecret, baseUrl } from "@/utils/request";
import { useI18n } from "vue-i18n";

const { t } = useI18n();

const props = defineProps({
    count: {
        type: Number,
        default: 1
    },
    modelValue: {
        type: String,
        default: ""
    },
    requestUrl: {
        type: String,
        default: "user/user/uploadImg"
    }
});
const files = ref<string[]>([]);
const emit = defineEmits(["update:modelValue", "change", "success", "fail"]);

interface UploadResult {
    ok: boolean;
    code: number;
    message: string;
    data: any;
    error?: any;
}

/** 单个文件上传；HTTP 成功但业务 code != 0 也算失败，统一交给调用方判断 */
const uploadOne = (file: string) =>
    new Promise<UploadResult>((resolve) => {
        uni.uploadFile({
            url: baseUrl + import.meta.env.VITE_API_PREFIX + props.requestUrl,
            filePath: file,
            name: "file",
            header: {
                Authorization: uni.getStorageSync("token"),
                Secret: getSecret()
            },
            success: (res) => {
                try {
                    const body = JSON.parse(res.data);
                    resolve({ ok: body.code === 0, code: body.code, message: body.message || "", data: body.data });
                } catch (error) {
                    resolve({ ok: false, code: -1, message: t("图片上传失败"), data: null, error });
                }
            },
            fail: (error) => {
                resolve({ ok: false, code: -1, message: t("图片上传失败"), data: null, error });
            }
        });
    });

/** 小程序端 showLoading 与 showToast 共用同一弹层，hideLoading 会把 toast 一起关掉，故先关 loading 再延时弹 toast */
const showToastLater = (title: string, icon: "success" | "none" = "none") => {
    setTimeout(() => {
        uni.showToast({ title, icon, duration: 2000 });
    }, 150);
};

const handleChoose = () => {
    uni.chooseImage({
        count: props.count,
        // 单图（头像）强制压缩，避免 4032x3024 / 2MB+ 相机原图在小程序 <image> 里解码失败
        sizeType: props.count === 1 ? ["compressed"] : ["original", "compressed"],
        success: async (res: any) => {
            uni.showLoading({
                title: t("上传中...")
            });
            const results = await Promise.all(res.tempFilePaths.map((file: string) => uploadOne(file)));
            uni.hideLoading();

            const failed = results.find((item) => !item.ok);
            if (failed) {
                const message = failed.message || t("图片上传失败");
                showToastLater(message);
                emit("fail", failed);
                return;
            }

            if (props.count > 1) {
                files.value.push(...results.map((item) => item.data));
                emit("update:modelValue", files.value);
            }
            showToastLater(t("图片上传成功"), "success");
            // 带上本地临时路径：调用方可立即用本地图预览，不必等服务端刷新 / 网络图片解码
            emit("success", { results, localPaths: res.tempFilePaths || [] });
            emit("change");
        },
        fail: () => {
            showToastLater(t("图片选择失败"));
            emit("fail", { message: t("图片选择失败") });
        }
    });
};
</script>

<style lang="scss" scoped></style>
