package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Feedback;
import com.amy.shopadmin.mapper.FeedbackMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台会员留言（对齐 Tigshop adminapi user/feedback） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/feedback")
public class AdminFeedbackController extends BaseController {

    private final FeedbackMapper feedbackMapper;

    @RequiresPermissions("shop:feedback:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "-1") Integer type,
                                 @RequestParam(required = false, defaultValue = "-1") Integer status) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<Feedback> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<Feedback> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            qw.and(w -> w.like("title", k).or().like("content", k).or().like("username", k));
        }
        if (type != null && type >= 0) qw.eq("type", type);
        if (status != null && status >= 0) qw.eq("status", status);
        qw.orderByDesc("id");
        Page<Feedback> res = feedbackMapper.selectPage(page, qw);
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    @RequiresPermissions("shop:feedback:query")
    @GetMapping("/detail")
    public R<Feedback> detail(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(feedbackMapper.selectById(id));
    }

    @RequiresPermissions("shop:feedback:add")
    @Log(title = "会员留言-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Feedback feedback) {
        if (feedback.getAddTime() == null) feedback.setAddTime(now());
        return R.ok(feedbackMapper.insert(feedback) > 0);
    }

    @RequiresPermissions("shop:feedback:edit")
    @Log(title = "会员留言-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Feedback feedback) {
        if (feedback.getId() == null) return R.fail("id不能为空");
        // 回复留言时置为已处理
        if (feedback.getStatus() == null) feedback.setStatus(1);
        return R.ok(feedbackMapper.updateById(feedback) > 0);
    }

    @RequiresPermissions("shop:feedback:remove")
    @Log(title = "会员留言-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(feedbackMapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:feedback:remove")
    @Log(title = "会员留言-batch", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam String type, @RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if ("del".equals(type)) {
            feedbackMapper.deleteBatchIds(ids);
            return R.ok(true);
        }
        return R.fail("#type 错误");
    }

    private static int now() { return (int) (System.currentTimeMillis() / 1000); }
}
