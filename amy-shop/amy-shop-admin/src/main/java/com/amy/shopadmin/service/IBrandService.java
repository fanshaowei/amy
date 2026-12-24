package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.Brand;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

/** 品牌服务 */
public interface IBrandService extends IService<Brand> {

    /** 品牌分页列表（按审核状态/显示/首字母过滤） */
    IPage<Brand> selectBrandList(Page<Brand> page, Brand query, String keyword);

    /** 审核品牌 */
    boolean audit(Integer brandId, Integer status, String rejectRemark);

    /** 待审核数量 */
    long countWaitingAudit();
}
