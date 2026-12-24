package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.domain.entity.Brand;
import com.amy.shopadmin.mapper.BrandMapper;
import com.amy.shopadmin.service.IBrandService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 品牌服务实现 */
@RequiredArgsConstructor
@Service
public class BrandServiceImpl extends ServiceImpl<BrandMapper, Brand> implements IBrandService {

    @Override
    public IPage<Brand> selectBrandList(Page<Brand> page, Brand query, String keyword) {
        // selectPage 第一个参数为 Page，分页拦截器自动完成 count+limit
        return baseMapper.selectPage(page, Wrappers.<Brand>lambdaQuery()
                .like(keyword != null && !keyword.isEmpty(), Brand::getBrandName, keyword)
                .eq(query.getIsShow() != null, Brand::getIsShow, query.getIsShow())
                .eq(query.getStatus() != null, Brand::getStatus, query.getStatus())
                .eq(query.getFirstWord() != null && !query.getFirstWord().isEmpty(),
                        Brand::getFirstWord, query.getFirstWord())
                .orderByAsc(Brand::getSortOrder)
                .orderByDesc(Brand::getBrandId));
    }

    @Override
    public boolean audit(Integer brandId, Integer status, String rejectRemark) {
        Brand update = new Brand();
        update.setBrandId(brandId);
        update.setStatus(status);
        update.setCheckStatus(status);
        update.setRejectRemark(rejectRemark);
        return updateById(update);
    }

    @Override
    public long countWaitingAudit() {
        return count(Wrappers.<Brand>lambdaQuery().eq(Brand::getStatus, 0));
    }
}
