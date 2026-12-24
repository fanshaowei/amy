package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.UserRankLog;
import com.amy.shopadmin.mapper.UserRankLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台会员等级变更日志（对齐 Tigshop adminapi user/userRankLog） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/userRankLog")
public class AdminUserRankLogController extends BaseController {

    private final UserRankLogMapper rankLogMapper;

    @RequiresPermissions("shop:userRankLog:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<UserRankLog> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<UserRankLog> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like("rank_name", keyword.trim());
        }
        qw.orderByDesc("change_time");
        Page<UserRankLog> res = rankLogMapper.selectPage(page, qw);
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }
}
