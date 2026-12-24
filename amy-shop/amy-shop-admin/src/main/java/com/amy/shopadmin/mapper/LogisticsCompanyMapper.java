package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.LogisticsCompany;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 物流公司数据层 */
@Mapper
public interface LogisticsCompanyMapper extends BaseMapper<LogisticsCompany> {

    IPage<LogisticsCompany> selectPageList(Page<LogisticsCompany> page,
                                       @Param("keyword") String keyword,
                                       @Param("shopId") Integer shopId);

    /** 全部可用物流（下单/发货下拉） */
    List<LogisticsCompany> selectAllShow(@Param("shopId") Integer shopId);
}
