package com.amy.system.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.amy.common.core.utils.StringUtils;
import com.amy.common.core.utils.poi.ExcelUtil;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.domain.AjaxResult;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.InnerAuth;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.system.api.domain.SysOperLog;
import com.amy.system.service.ISysOperLogService;

/**
 * 操作日志记录
 * 
 * @author amy
 */
@RestController
@RequestMapping("/operlog")
public class SysOperlogController extends BaseController
{
    @Autowired
    private ISysOperLogService operLogService;

    @RequiresPermissions("system:operlog:list")
    @GetMapping("/list")
    public TableDataInfo list(SysOperLog operLog)
    {
        startPage();
        List<SysOperLog> list = operLogService.selectOperLogList(operLog);
        return getDataTable(list);
    }

    @Log(title = "操作日志", businessType = BusinessType.EXPORT)
    @RequiresPermissions("system:operlog:export")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysOperLog operLog)
    {
        List<SysOperLog> list = operLogService.selectOperLogList(operLog);
        // 导出前把请求参数格式化成可读文本（仅影响导出内容，不改动库里的原始数据）：
        // 差异日志 →「目标 变更对比：字段：旧值 → 新值；…」，普通 JSON →「key: value」拼接
        list.forEach(log -> log.setOperParam(formatOperParamForExport(log.getOperParam())));
        ExcelUtil<SysOperLog> util = new ExcelUtil<SysOperLog>(SysOperLog.class);
        util.exportExcel(response, list, "操作日志");
    }

    /**
     * 请求参数格式化为可读文本（用于 Excel 导出）：
     * 1. 差异日志（{"__diff__": {...}}）：目标 + 逐条「字段：旧值 → 新值」；
     * 2. 普通 JSON 对象：「key: value」用「；」拼接，嵌套对象/数组保留紧凑 JSON；
     * 3. 其余（非 JSON 等）原样返回。
     */
    static String formatOperParamForExport(String operParam)
    {
        if (StringUtils.isEmpty(operParam))
        {
            return operParam;
        }
        try
        {
            Object parsed = JSON.parse(operParam);
            if (parsed instanceof JSONObject)
            {
                JSONObject json = (JSONObject) parsed;
                Object diff = json.get("__diff__");
                if (diff instanceof JSONObject)
                {
                    return formatDiffForExport((JSONObject) diff);
                }
                return joinKeyValue(json);
            }
        }
        catch (Exception ignored)
        {
            // 非 JSON（如查询串），原样导出
        }
        return operParam;
    }

    /**
     * 差异日志转文本，例：「【杨丽萍太阳宫艺术空间】变更对比：共 2 处修改：开始时间：09:00:00 → 13:00:00；展示状态：展示 → 隐藏」
     */
    private static String formatDiffForExport(JSONObject diff)
    {
        StringBuilder sb = new StringBuilder();
        String target = diff.getString("target");
        if (StringUtils.isNotBlank(target))
        {
            sb.append("【").append(target).append("】");
        }
        JSONArray items = diff.getJSONArray("items");
        List<String> parts = new ArrayList<>();
        if (items != null)
        {
            for (int i = 0; i < items.size(); i++)
            {
                JSONObject item = items.getJSONObject(i);
                if (item == null)
                {
                    continue;
                }
                String label = StringUtils.defaultIfBlank(item.getString("label"), item.getString("field"));
                String oldVal = StringUtils.defaultIfBlank(item.getString("oldValue"), "（空）");
                String newVal = StringUtils.defaultIfBlank(item.getString("newValue"), "（空）");
                parts.add(label + "：" + oldVal + " → " + newVal);
            }
        }
        sb.append("变更对比：共 ").append(parts.size()).append(" 处修改");
        if (!parts.isEmpty())
        {
            sb.append("：").append(String.join("；", parts));
        }
        return sb.toString();
    }

    /**
     * 普通 JSON 对象参数转「key: value」文本；嵌套对象/数组保留紧凑 JSON。
     */
    private static String joinKeyValue(JSONObject json)
    {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Object> entry : json.entrySet())
        {
            Object value = entry.getValue();
            String text = value == null ? "" : (value instanceof JSONObject || value instanceof JSONArray
                    ? value.toString() : String.valueOf(value));
            parts.add(entry.getKey() + ": " + text);
        }
        return String.join("；", parts);
    }

    @Log(title = "操作日志", businessType = BusinessType.DELETE)
    @RequiresPermissions("system:operlog:remove")
    @DeleteMapping("/{operIds}")
    public AjaxResult remove(@PathVariable Long[] operIds)
    {
        return toAjax(operLogService.deleteOperLogByIds(operIds));
    }

    @RequiresPermissions("system:operlog:remove")
    @Log(title = "操作日志", businessType = BusinessType.CLEAN)
    @DeleteMapping("/clean")
    public AjaxResult clean()
    {
        operLogService.cleanOperLog();
        return success();
    }

    @InnerAuth
    @PostMapping
    public AjaxResult add(@RequestBody SysOperLog operLog)
    {
        return toAjax(operLogService.insertOperlog(operLog));
    }
}
