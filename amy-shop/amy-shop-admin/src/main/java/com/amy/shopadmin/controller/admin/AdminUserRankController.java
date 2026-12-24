package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.UserRank;
import com.amy.shopadmin.mapper.UserRankMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台会员等级（对齐 Tigshop adminapi user/userRank） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/userRank")
public class AdminUserRankController extends BaseController {

    private final UserRankMapper rankMapper;

    @RequiresPermissions("shop:userRank:list")
    @GetMapping("/list")
    public R<TableDataInfo> list() {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<UserRank> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        Page<UserRank> res = rankMapper.selectPage(page, Wrappers.<UserRank>lambdaQuery()
                .orderByAsc(UserRank::getMinGrowthPoints));
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    @RequiresPermissions("shop:userRank:query")
    @GetMapping("/detail")
    public R<UserRank> detail(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(rankMapper.selectById(id));
    }

    @RequiresPermissions("shop:userRank:edit")
    @Log(title = "会员等级-update", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody UserRank rank) {
        if (rank.getRankId() == null) return R.fail("等级id不能为空");
        if (rank.getRankName() == null || rank.getRankName().trim().isEmpty()) return R.fail("等级名称不能为空");
        return R.ok(rankMapper.updateById(rank) > 0);
    }
}
