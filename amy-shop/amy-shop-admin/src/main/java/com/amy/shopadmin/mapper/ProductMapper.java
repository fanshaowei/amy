package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Product;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 商品数据层：简单CRUD走BaseMapper；后台多条件列表(join分类/品牌)、前台在售列表走XML。
 */
@Mapper
public interface ProductMapper extends BaseMapper<Product> {

    /** 后台商品列表（多条件过滤 + 关联分类/品牌名称） */
    IPage<Product> selectProductList(Page<Product> page,
                                     @Param("product") Product product,
                                     @Param("keyword") String keyword,
                                     @Param("categoryId") Integer categoryId,
                                     @Param("brandId") Integer brandId,
                                     @Param("shopId") Integer shopId,
                                     @Param("productStatus") Integer productStatus,
                                     @Param("checkStatus") Integer checkStatus,
                                     @Param("isDelete") Integer isDelete,
                                     @Param("sortField") String sortField,
                                     @Param("sortOrder") String sortOrder,
                                     @Param("ids") List<Integer> ids);

    /** 前台在售商品列表（is_delete=0 且 product_status=1） */
    IPage<Product> selectOnSaleProductList(Page<Product> page,
                                           @Param("product") Product product,
                                           @Param("keyword") String keyword,
                                           @Param("categoryId") Integer categoryId,
                                           @Param("categoryIds") List<Integer> categoryIds,
                                           @Param("brandId") Integer brandId,
                                           @Param("ids") List<Integer> ids,
                                           @Param("sortField") String sortField,
                                           @Param("sortOrder") String sortOrder);

    /** 待审核商品数量 */
    int countWaitingChecked(@Param("shopId") Integer shopId);

    /** 按商品名/货号分词联想（getParticiple 用） */
    List<String> selectProductNamesForSearch(@Param("keyword") String keyword, @Param("limit") Integer limit);

    /** 商品详情视频列表（对齐 ProductVideoService::getProductVideoList） */
    @Select("select id, video_id, product_id, video_url, video_cover, format " +
            "from product_video where product_id = #{productId} order by video_id asc")
    List<Map<String, Object>> selectVideos(@Param("productId") Integer productId);
}
