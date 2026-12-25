package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.User;
import com.amy.shopadmin.domain.entity.UserPointsLog;
import com.amy.shopadmin.mapper.UserMapper;
import com.amy.shopadmin.mapper.UserPointsLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;

/** 后台会员积分日志（对齐 Tigshop adminapi user/userPointsLog） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/userPointsLog")
public class AdminUserPointsLogController extends BaseController {

    private final UserPointsLogMapper pointsLogMapper;
    private final UserMapper userMapper;

    @RequiresPermissions("shop:userPointsLog:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false) String sortField,
                                 @RequestParam(required = false) String sortOrder) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<UserPointsLog> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<UserPointsLog> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            // 先按用户名/手机查到 user_id
            List<User> users = userMapper.selectList(Wrappers.<User>lambdaQuery()
                    .like(User::getUsername, k).or().like(User::getMobile, k).or().like(User::getNickname, k));
            if (users.isEmpty()) {
                return R.ok(new TableDataInfo(List.of(), 0));
            }
            qw.in("user_id", users.stream().map(User::getUserId).toList());
        }
        String column = "changeTime".equals(sortField) ? "change_time"
                : "points".equals(sortField) ? "points" : null;
        if (column != null) {
            boolean asc = "asc".equalsIgnoreCase(sortOrder) || "ascend".equalsIgnoreCase(sortOrder);
            qw.orderBy(true, asc, column);
        } else {
            qw.orderByDesc("change_time");
        }
        Page<UserPointsLog> res = pointsLogMapper.selectPage(page, qw);
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    @RequiresPermissions("shop:userPointsLog:query")
    @GetMapping("/getPoints")
    public R<Integer> getPoints(@RequestParam(defaultValue = "0") Integer userId) {
        User user = userMapper.selectById(userId);
        return R.ok(user == null || user.getPoints() == null ? 0 : user.getPoints());
    }

    @RequiresPermissions("shop:userPointsLog:remove")
    @Log(title = "积分日志-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(pointsLogMapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:userPointsLog:remove")
    @Log(title = "积分日志-batch", businessType = BusinessType.UPDATE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam String type, @RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return R.fail("未选择项目");
        if ("del".equals(type)) {
            pointsLogMapper.deleteBatchIds(ids);
            return R.ok(true);
        }
        return R.fail("#type 错误");
    }
}
