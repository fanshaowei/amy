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
import com.amy.shopadmin.domain.entity.UserCompany;
import com.amy.shopadmin.mapper.UserCompanyMapper;
import com.amy.shopadmin.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 后台企业认证（对齐 Tigshop adminapi user/userCompany） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/userCompany")
public class AdminUserCompanyController extends BaseController {

    private final UserCompanyMapper companyMapper;
    private final UserMapper userMapper;

    @RequiresPermissions("shop:userCompany:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "-1") Integer type,
                                 @RequestParam(required = false, defaultValue = "0") Integer status) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<UserCompany> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<UserCompany> qw = new QueryWrapper<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            String k = keyword.trim();
            qw.and(w -> w.like("company_name", k).or().like("contact_name", k).or().like("contact_mobile", k));
        }
        if (type != null && type >= 0) qw.eq("type", type);
        if (status != null && status > 0) qw.eq("status", status);
        qw.orderByDesc("id");
        Page<UserCompany> res = companyMapper.selectPage(page, qw);
        return R.ok(new TableDataInfo(res.getRecords(), (int) res.getTotal()));
    }

    @RequiresPermissions("shop:userCompany:query")
    @GetMapping("/detail")
    public R<UserCompany> detail(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(companyMapper.selectById(id));
    }

    @RequiresPermissions("shop:userCompany:edit")
    @Log(title = "企业认证-audit", businessType = BusinessType.UPDATE)
    @PostMapping("/audit")
    public R<Boolean> audit(@RequestParam(defaultValue = "0") Integer id,
                            @RequestParam(defaultValue = "1") Integer status,
                            @RequestParam(required = false) String auditRemark) {
        UserCompany c = companyMapper.selectById(id);
        if (c == null) return R.fail("企业认证不存在");
        UserCompany upd = new UserCompany();
        upd.setId(id);
        upd.setStatus(status);
        upd.setAuditRemark(auditRemark);
        upd.setAuditTime(now());
        companyMapper.updateById(upd);
        // 同步会员认证标记
        User user = userMapper.selectById(c.getUserId());
        if (user != null) {
            User u = new User();
            u.setUserId(c.getUserId());
            u.setIsCompanyAuth(status == 2 ? 1 : 0);
            userMapper.updateById(u);
        }
        return R.ok(true);
    }

    @RequiresPermissions("shop:userCompany:remove")
    @Log(title = "企业认证-del", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam(defaultValue = "0") Integer id) {
        return R.ok(companyMapper.deleteById(id) > 0);
    }

    private static int now() { return (int) (System.currentTimeMillis() / 1000); }
}
