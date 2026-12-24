package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.domain.entity.Decorate;
import com.amy.shopadmin.mapper.DecorateMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 移动端装修编辑器，对齐原版：
 * adminapi/route/decorate.php 中 decorate/decorate 组的 detail / loadDraftData / saveDraft / publish，
 * 以及 adminapi/controller/decorate/Decorate.php、service/admin/decorate/DecorateService.php。
 *
 * <p>decorate.data / draft_data 在库里是 camelCase JSON 文本，原版模型有 json 转换，
 * 详情接口对外返回解析后的对象；保存时把前端传入的 data 对象序列化回字符串。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/decorate/decorate")
public class AdminDecorateEditorController {

    private static final String EDIT = "shop:mobileDecorate:edit";

    private final DecorateMapper decorateMapper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Decorate::detail：按 id 查；id 为空时原版按 decorate_type + parent_id + locale_id 查。
     * 返回字段含 data（解析后的对象）与 draftData（解析后的草稿对象或 null）。
     */
    @GetMapping("/detail")
    public R<Map<String, Object>> detail(@RequestParam(required = false) Integer id,
                                         @RequestParam(name = "decorateType", required = false) Integer decorateType,
                                         @RequestParam(name = "decorate_type", required = false) Integer decorateTypeSnake,
                                         @RequestParam(name = "localeId", required = false) Integer localeId,
                                         @RequestParam(name = "locale_id", required = false) Integer localeIdSnake,
                                         @RequestParam(name = "parentId", required = false) Integer parentId,
                                         @RequestParam(name = "parent_id", required = false) Integer parentIdSnake) {
        Decorate row = null;
        if (id != null && id > 0) {
            row = decorateMapper.selectById(id);
        } else {
            int type = decorateType != null ? decorateType : (decorateTypeSnake != null ? decorateTypeSnake : 1);
            int locale = localeId != null ? localeId : (localeIdSnake != null ? localeIdSnake : 0);
            int parent = parentId != null ? parentId : (parentIdSnake != null ? parentIdSnake : 0);
            row = decorateMapper.selectOne(new LambdaQueryWrapper<Decorate>()
                    .eq(Decorate::getDecorateType, type)
                    .eq(Decorate::getParentId, parent)
                    .eq(Decorate::getLocaleId, locale)
                    .orderByAsc(Decorate::getDecorateId)
                    .last("limit 1"));
        }
        if (row == null) return R.ok(null);
        return R.ok(toDetail(row));
    }

    /** Decorate::loadDraftData：返回草稿 data（无草稿返回空数组，对齐原版 []） */
    @GetMapping("/loadDraftData")
    public R<Object> loadDraftData(@RequestParam Integer id) {
        Decorate row = id == null || id <= 0 ? null : decorateMapper.selectById(id);
        if (row == null) return R.ok(new ArrayList<>());
        Object draft = parseJson(row.getDraftData());
        return R.ok(draft == null ? new ArrayList<>() : draft);
    }

    /** Decorate::saveDraft：把编辑中的 modules 存入 draft_data */
    @PostMapping("/saveDraft")
    public R<Boolean> saveDraft(@RequestBody Map<String, Object> body) {
        Integer id = intOf(first(body, "id", "decorateId", "decorate_id"));
        if (id == null || id <= 0) return R.fail("#id错误");
        Decorate exists = decorateMapper.selectById(id);
        if (exists == null) return R.fail("#不存在的模板");
        Object data = first(body, "data");
        String json = serialize(data);
        if (json == null) return R.fail("装修数据格式错误");

        Decorate update = new Decorate();
        update.setDecorateId(id);
        update.setDraftData(json);
        update.setUpdateTime(now());
        decorateMapper.updateById(update);
        return R.ok(true);
    }

    /** Decorate::publish：发布 data、status=1 并清空草稿 */
    @PostMapping("/publish")
    public R<Boolean> publish(@RequestBody Map<String, Object> body) {
        Integer id = intOf(first(body, "id", "decorateId", "decorate_id"));
        if (id == null || id <= 0) return R.fail("#id错误");
        Decorate exists = decorateMapper.selectById(id);
        if (exists == null) return R.fail("#不存在的模板");
        Object data = first(body, "data");
        String json = serialize(data);
        if (json == null) return R.fail("装修数据格式错误");

        Decorate update = new Decorate();
        update.setDecorateId(id);
        update.setData(json);
        update.setDraftData("");
        update.setStatus(1);
        update.setUpdateTime(now());
        decorateMapper.updateById(update);
        return R.ok(true);
    }

    private Map<String, Object> toDetail(Decorate row) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("decorateId", row.getDecorateId());
        item.put("decorateTitle", row.getDecorateTitle());
        item.put("decorateType", row.getDecorateType());
        item.put("isHome", row.getIsHome());
        item.put("status", row.getStatus());
        item.put("shopId", row.getShopId());
        item.put("localeId", row.getLocaleId());
        item.put("parentId", row.getParentId());
        item.put("updateTime", row.getUpdateTime());
        item.put("data", parseJson(row.getData()));
        item.put("draftData", parseJson(row.getDraftData()));
        return item;
    }

    private Object parseJson(String raw) {
        if (!StringUtils.hasText(raw)) return null;
        try {
            return objectMapper.readValue(raw, Object.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String serialize(Object data) {
        if (data == null) return null;
        if (data instanceof String text) return StringUtils.hasText(text) ? text : null;
        try {
            return objectMapper.writeValueAsString(data);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Object first(Map<String, Object> body, String... keys) {
        if (body == null) return null;
        for (String key : keys) {
            if (body.containsKey(key)) return body.get(key);
        }
        return null;
    }

    private static Integer intOf(Object value) {
        if (value == null) return null;
        if (value instanceof Number n) return n.intValue();
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static int now() {
        return (int) Instant.now().getEpochSecond();
    }
}
