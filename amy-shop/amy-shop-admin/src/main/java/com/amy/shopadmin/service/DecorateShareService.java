package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.Decorate;
import com.amy.shopadmin.domain.entity.DecorateShare;
import com.amy.shopadmin.mapper.DecorateMapper;
import com.amy.shopadmin.mapper.DecorateShareMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.net.URI;

/**
 * 装修模板分享与导入，对齐 Tigshop service/admin/decorate/DecorateShareService.php：
 * 生成 6 位 sn + 5 位 token，有效期 7 天；导入时按 sn/token 找回模板并复制一份。
 * 与原版不同点：原版 import 通过 HTTP 请求外部分享链接，这里直接解析本地分享码，
 * 使同一套后台自洽，无需依赖 Tigshop 官方站。
 */
@Service
@RequiredArgsConstructor
public class DecorateShareService {

    private static final int SN_NUM = 6;
    private static final int TOKEN_NUM = 5;
    private static final int EXPIRY_TIME = 7 * 86400;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DecorateShareMapper shareMapper;
    private final DecorateMapper decorateMapper;

    /** 原版 DecorateShareService::share */
    public Map<String, Object> share(int decorateId) {
        Decorate source = decorateMapper.selectById(decorateId);
        if (source == null) return null;
        int now = now();
        String sn = randomNum(SN_NUM, false);
        String token = randomNum(TOKEN_NUM, true);
        DecorateShare entity = new DecorateShare();
        entity.setShareSn(sn);
        entity.setShareToken(token);
        entity.setDecorateId(decorateId);
        entity.setValidTime(now + EXPIRY_TIME);
        entity.setCreateTime(now);
        entity.setUpdateTime(now);
        shareMapper.insert(entity);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("sn", sn);
        result.put("token", token);
        result.put("apiUrl", "/api/home/share/import?sn=" + sn + "&token=" + token);
        return result;
    }

    /** 原版 DecorateShareService::getInfoBySn */
    public Map<String, Object> getInfoBySn(String sn, String token) {
        if (!StringUtils.hasText(sn) || !StringUtils.hasText(token)) return null;
        DecorateShare share = shareMapper.selectOne(new LambdaQueryWrapper<DecorateShare>()
                .eq(DecorateShare::getShareToken, token)
                .last("limit 1"));
        if (share == null || !sn.equals(share.getShareSn())) return null;
        if (share.getValidTime() != null && share.getValidTime() < now()) return null;
        Decorate decorate = decorateMapper.selectById(share.getDecorateId());
        if (decorate == null) return null;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("decorateId", decorate.getDecorateId());
        result.put("decorateTitle", decorate.getDecorateTitle());
        result.put("data", decorate.getData());
        result.put("draftData", decorate.getDraftData());
        result.put("decorateType", decorate.getDecorateType());
        result.put("isHome", decorate.getIsHome());
        result.put("status", decorate.getStatus());
        result.put("shopId", decorate.getShopId());
        result.put("localeId", decorate.getLocaleId());
        result.put("parentId", decorate.getParentId());
        return result;
    }

    /** 原版 DecorateShare::import：解析分享链接中的 sn/token 并复制模板 */
    @Transactional(rollbackFor = Exception.class)
    public boolean importByUrl(String url) {
        if (!StringUtils.hasText(url)) return false;
        String text = URLDecoder.decode(url.trim(), StandardCharsets.UTF_8);
        Map<String, String> params = new LinkedHashMap<>();
        try {
            URI uri = new URL(text).toURI();
            String query = uri.getRawQuery();
            if (query != null) {
                for (String pair : query.split("&")) {
                    int idx = pair.indexOf('=');
                    if (idx > 0) {
                        params.put(URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8),
                                URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8));
                    }
                }
            }
        } catch (Exception ignored) {
            return false;
        }
        String sn = params.get("sn");
        String token = params.get("token");
        if (!StringUtils.hasText(sn) || !StringUtils.hasText(token)) return false;
        Map<String, Object> source = getInfoBySn(sn, token);
        if (source == null) return false;
        Decorate copy = new Decorate();
        copy.setDecorateTitle(str(source.get("decorateTitle")));
        copy.setData(str(source.get("data")));
        copy.setDraftData(str(source.get("draftData")));
        copy.setDecorateType(num(source.get("decorateType")));
        copy.setIsHome(0);
        copy.setStatus(0);
        copy.setShopId(0);
        copy.setLocaleId(num(source.get("localeId")));
        copy.setParentId(num(source.get("parentId")));
        copy.setUpdateTime(now());
        return decorateMapper.insert(copy) > 0;
    }

    private String randomNum(int length, boolean checkTokenActive) {
        while (true) {
            StringBuilder sb = new StringBuilder(length);
            for (int i = 0; i < length; i++) sb.append(RANDOM.nextInt(10));
            String candidate = sb.toString();
            LambdaQueryWrapper<DecorateShare> q = new LambdaQueryWrapper<>();
            if (checkTokenActive) q.eq(DecorateShare::getShareToken, candidate)
                    .ge(DecorateShare::getValidTime, now());
            else q.eq(DecorateShare::getShareSn, candidate);
            if (shareMapper.selectCount(q) == 0) return candidate;
        }
    }

    private String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private Integer num(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private int now() {
        return (int) Instant.now().getEpochSecond();
    }
}
