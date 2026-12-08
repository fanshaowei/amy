package com.amy.sunpalaceartspace.service.impl;

import com.amy.sunpalaceartspace.constant.MiniStyleConstant;
import com.amy.sunpalaceartspace.domain.req.MinaAppStyleReq;
import com.amy.sunpalaceartspace.domain.resp.mina.MinaAppStyleResp;
import com.amy.sunpalaceartspace.mapper.MiniStyleConfigMapper;
import com.amy.sunpalaceartspace.service.IMiniStyleService;
import com.fasterxml.jackson.databind.JsonNode;
import com.amy.common.security.utils.SecurityUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 小程序主题配置读取实现
 *
 * <p>配置键固定为 spas.mini.style，值为 JSON 字符串，例如：
 * <pre>
 * {"primary":"#5b6cf6","primaryLight":"#8b5cf6","navBackground":"#14264C","tabSelectedColor":"#F0CF94"}
 * </pre>
 * 只接受合法 hex 颜色，其余字段回退默认值，避免后台误填破坏小程序样式。</p>
 *
 * @author amy
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MiniStyleServiceImpl implements IMiniStyleService {
    /** 小程序主题独立配置键：与 amy-ui 的 sys.style.settings 无任何关联 */
    public static final String CONFIG_KEY = MiniStyleConstant.CONFIG_KEY;

    private final MiniStyleConfigMapper miniStyleConfigMapper;
    private final ObjectMapper objectMapper;

    @Override
    public MinaAppStyleResp getStyle() {
        MinaAppStyleResp fallback = MinaAppStyleResp.defaults();
        try {
            String raw = miniStyleConfigMapper.selectConfigValue(CONFIG_KEY);
            if (!StringUtils.hasText(raw)) {
                return fallback;
            }
            JsonNode root = objectMapper.readTree(raw);
            if (root == null || !root.isObject()) {
                return fallback;
            }
            return MinaAppStyleResp.builder()
                    .primary(color(root, "primary", fallback.getPrimary()))
                    .primaryLight(color(root, "primaryLight", fallback.getPrimaryLight()))
                    .navBackground(color(root, "navBackground", fallback.getNavBackground()))
                    .tabSelectedColor(color(root, "tabSelectedColor", fallback.getTabSelectedColor()))
                    .cardBackground(color(root, "cardBackground", fallback.getCardBackground()))
                    .emblemSrc(text(root, "emblemSrc", fallback.getEmblemSrc()))
                    .build();
        } catch (Exception e) {
            log.warn("读取小程序主题配置 {} 失败，使用默认值", CONFIG_KEY, e);
            return fallback;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveStyle(MinaAppStyleReq req) {
        // 用与读取相同的 Resp 结构落库：存/读字段严格一致，
        // 日后请求 DTO 增加字段也不会污染 spas.mini.style 的 JSON
        MinaAppStyleResp style = MinaAppStyleResp.builder()
                .primary(req.getPrimary())
                .primaryLight(req.getPrimaryLight())
                .navBackground(req.getNavBackground())
                .tabSelectedColor(req.getTabSelectedColor())
                .cardBackground(req.getCardBackground())
                .emblemSrc(req.getEmblemSrc())
                .build();
        final String value;
        try {
            value = objectMapper.writeValueAsString(style);
        } catch (Exception e) {
            throw new IllegalArgumentException("小程序主题配置序列化失败", e);
        }
        String username = SecurityUtils.getUsername();
        Long configId = miniStyleConfigMapper.selectConfigId(CONFIG_KEY);
        if (configId != null) {
            miniStyleConfigMapper.updateConfigValue(configId, value, username);
        } else {
            miniStyleConfigMapper.insertConfig(CONFIG_KEY, value, username);
        }
    }

    private static String color(JsonNode root, String field, String fallback) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || !node.isTextual()) {
            return fallback;
        }
        String value = node.asText().trim();
        return value.matches(MiniStyleConstant.HEX_COLOR_PATTERN) ? value : fallback;
    }

    /**
     * 非色值文本字段（如图片地址）：不校验颜色格式，允许空串表示「清空/不显示」，
     * 只去掉首尾空白并限制长度，超长视为脏数据回退默认值。
     */
    private static String text(JsonNode root, String field, String fallback) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || !node.isTextual()) {
            return fallback;
        }
        String value = node.asText().trim();
        return value.length() > 512 ? fallback : value;
    }
}
