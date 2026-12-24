package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.UserMessage;
import com.amy.shopadmin.domain.entity.UserMessageLog;
import com.amy.shopadmin.mapper.UserMessageLogMapper;
import com.amy.shopadmin.mapper.UserMessageMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

/** 后台站内信（对齐 Tigshop adminapi user/userMessageLog） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/userMessageLog")
public class AdminUserMessageLogController extends BaseController {

    private final UserMessageLogMapper messageLogMapper;
    private final UserMessageMapper messageMapper;

    @RequiresPermissions("shop:userMessageLog:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<UserMessageLog> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<UserMessageLog> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like("message_title", keyword.trim());
        }
        qw.orderByDesc("send_time");
        Page<UserMessageLog> res = messageLogMapper.selectPage(page, qw);
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    @RequiresPermissions("shop:userMessageLog:query")
    @GetMapping("/detail")
    public R<UserMessageLog> detail(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(messageLogMapper.selectById(id));
    }

    @RequiresPermissions("shop:userMessageLog:add")
    @Log(title = "站内信-create", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody UserMessageLog log) {
        if (log.getSendTime() == null) log.setSendTime(now());
        if (log.getIsRecall() == null) log.setIsRecall(0);
        messageLogMapper.insert(log);
        // 展开为会员站内信：user_ids JSON 数组或按等级
        dispatch(log);
        return R.ok(true);
    }

    @RequiresPermissions("shop:userMessageLog:edit")
    @Log(title = "站内信-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody UserMessageLog log) {
        if (log.getMessageLogId() == null) return R.fail("id不能为空");
        return R.ok(messageLogMapper.updateById(log) > 0);
    }

    /** 撤回：打标记并删除已投递的站内信 */
    @RequiresPermissions("shop:userMessageLog:edit")
    @Log(title = "站内信-recall", businessType = BusinessType.UPDATE)
    @PostMapping("/recall")
    public R<Boolean> recall(@RequestParam(defaultValue = "0") Integer id) {
        UserMessageLog log = messageLogMapper.selectById(id);
        if (log == null) return R.fail("站内信不存在");
        UserMessageLog upd = new UserMessageLog();
        upd.setMessageLogId(id);
        upd.setIsRecall(1);
        messageLogMapper.updateById(upd);
        messageMapper.delete(com.baomidou.mybatisplus.core.toolkit.Wrappers.<UserMessage>lambdaQuery()
                .eq(UserMessage::getMessageLogId, id));
        return R.ok(true);
    }

    @RequiresPermissions("shop:userMessageLog:remove")
    @Log(title = "站内信-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam(defaultValue = "0") Integer id) {
        messageMapper.delete(com.baomidou.mybatisplus.core.toolkit.Wrappers.<UserMessage>lambdaQuery()
                .eq(UserMessage::getMessageLogId, id));
        return R.ok(messageLogMapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:userMessageLog:remove")
    @Log(title = "站内信-batch", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam String type, @RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if ("del".equals(type)) {
            for (Integer id : ids) {
                messageMapper.delete(com.baomidou.mybatisplus.core.toolkit.Wrappers.<UserMessage>lambdaQuery()
                        .eq(UserMessage::getMessageLogId, id));
            }
            messageLogMapper.deleteBatchIds(ids);
            return R.ok(true);
        }
        return R.fail("#type 错误");
    }

    /** 按 user_ids 展开投递；user_ids 为空则按 user_rank 投递 */
    private void dispatch(UserMessageLog log) {
        List<Integer> userIds = new ArrayList<>();
        String raw = log.getUserIds();
        if (raw != null && !raw.isEmpty()) {
            String s = raw.replace("[", "").replace("]", "").replace("\"", "").trim();
            if (!s.isEmpty()) {
                for (String p : s.split(",")) {
                    try { userIds.add(Integer.valueOf(p.trim())); } catch (Exception ignored) {}
                }
            }
        }
        if (userIds.isEmpty()) return; // 按等级群发依赖会员筛选，后续按需补充
        for (Integer uid : userIds) {
            UserMessage m = new UserMessage();
            m.setUserId(uid);
            m.setMessageLogId(log.getMessageLogId());
            m.setUserRank(log.getUserRank() == null ? 0 : log.getUserRank());
            m.setTitle(log.getMessageTitle());
            m.setContent(log.getMessageContent());
            m.setLink(log.getMessageLink());
            m.setIsRead(0);
            m.setAddTime(now());
            messageMapper.insert(m);
        }
    }

    private static int now() { return (int) (System.currentTimeMillis() / 1000); }
}
