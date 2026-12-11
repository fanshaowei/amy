package com.amy.common.log.diff;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 操作日志字段级变更差异载体。
 *
 * <p>业务方法在修改数据前把「修改前 / 修改后」的字段级差异通过 {@link LogDiffHolder}
 * 放入当前线程，由 {@code LogAspect} 在落库前取出，序列化进 {@code sys_oper_log.oper_param}
 * （结构为 {@code {"__diff__": {...}}}）。前端操作日志详情识别到 {@code __diff__} 键后
 * 渲染可视化「变更对比」；老日志不含该键，仍走原有纯 JSON 展示，完全向后兼容。</p>
 *
 * @author amy
 */
public class OperateDiff {

    /** 值展示类型：普通文本 */
    public static final String TYPE_TEXT = "text";
    /** 值展示类型：时间（HH:mm:ss） */
    public static final String TYPE_TIME = "time";
    /** 值展示类型：数字（含单位） */
    public static final String TYPE_NUMBER = "number";
    /** 值展示类型：开关/状态类，前端渲染为标签 */
    public static final String TYPE_BOOL = "bool";
    /** 值展示类型：富文本（后端已剔除 HTML 标签） */
    public static final String TYPE_RICH = "rich";

    /** 单个字段的变更项 */
    public static class DiffItem {
        /** 字段名（业务属性名，用于前端 key） */
        private String field;
        /** 展示名（中文，如「开始时间」） */
        private String label;
        /** 修改前的展示值 */
        private String oldValue;
        /** 修改后的展示值 */
        private String newValue;
        /** 值展示类型：text/time/number/bool/rich */
        private String type;

        public DiffItem(String field, String label, String oldValue, String newValue, String type) {
            this.field = field;
            this.label = label;
            this.oldValue = oldValue;
            this.newValue = newValue;
            this.type = type;
        }

        public String getField() { return field; }
        public String getLabel() { return label; }
        public String getOldValue() { return oldValue; }
        public String getNewValue() { return newValue; }
        public String getType() { return type; }
    }

    /** 操作对象名称（如项目名称），可为空 */
    private String target;

    /** 变更项列表 */
    private final List<DiffItem> items = new ArrayList<>();

    private OperateDiff(String target) {
        this.target = target;
    }

    public static OperateDiff of(String target) {
        return new OperateDiff(target);
    }

    /**
     * 记录一个变更项（不做任何相等性判断，调用方自行保证确实发生了变化）。
     */
    public OperateDiff addItem(String field, String label, String oldDisplay, String newDisplay, String type) {
        items.add(new DiffItem(field, label, abbreviate(oldDisplay), abbreviate(newDisplay), type));
        return this;
    }

    /**
     * 当新旧值确实不同（且新值非空）时记录一个变更项。
     *
     * <p>新值为 {@code null} 视为「表单未提交该字段」，与 MyBatis-Plus
     * {@code updateById} 跳过 null 列的语义一致，不记录。</p>
     *
     * @param oldRaw  修改前的原始值
     * @param newRaw  修改后的原始值
     * @param type    值展示类型
     */
    public OperateDiff addIfChanged(String field, String label, Object oldRaw, Object newRaw, String type) {
        return addIfChanged(field, label, oldRaw, newRaw,
                oldRaw == null ? null : String.valueOf(oldRaw),
                newRaw == null ? null : String.valueOf(newRaw), type);
    }

    /**
     * 同 {@link #addIfChanged(String, String, Object, Object, String)}，但用调用方格式化好的展示值。
     */
    public OperateDiff addIfChanged(String field, String label, Object oldRaw, Object newRaw,
                                    String oldDisplay, String newDisplay, String type) {
        if (newRaw == null || Objects.equals(oldRaw, newRaw)) {
            return this;
        }
        return addItem(field, label, oldDisplay, newDisplay, type);
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public String getTarget() { return target; }
    public List<DiffItem> getItems() { return Collections.unmodifiableList(items); }

    /**
     * 展示值截断：oper_param 列为 varchar(2000)，超长值（如富文本）最多保留 300 字符。
     */
    private static String abbreviate(String value) {
        if (value == null) {
            return null;
        }
        return value.length() > 300 ? value.substring(0, 300) + "…" : value;
    }
}
