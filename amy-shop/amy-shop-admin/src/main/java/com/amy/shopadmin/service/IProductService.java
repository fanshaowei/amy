package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.dto.ProductAttrGroupDTO;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.domain.entity.ProductSku;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

import java.util.List;
import java.util.Map;

/** 商品服务：通用CRUD继承IService，商品特有的聚合/复制/审核在此定义 */
public interface IProductService extends IService<Product> {

    /** 后台商品分页列表 */
    IPage<Product> selectProductList(Page<Product> page, Product query, String keyword,
                                     Integer categoryId, Integer brandId, Integer shopId,
                                     Integer productStatus, Integer checkStatus, Integer isDelete,
                                     String sortField, String sortOrder, List<Integer> ids);

    /** 前台在售商品分页列表 */
    IPage<Product> selectOnSaleList(Page<Product> page, Product query, String keyword,
                                    Integer categoryId, List<Integer> categoryIds, Integer brandId,
                                    List<Integer> ids, String sortField, String sortOrder);

    /** 前台在售商品分页列表（精确单个分类，兼容旧调用） */
    default IPage<Product> selectOnSaleList(Page<Product> page, Product query, String keyword,
                                            Integer categoryId, Integer brandId, List<Integer> ids,
                                            String sortField, String sortOrder) {
        return selectOnSaleList(page, query, keyword, categoryId, null, brandId, ids, sortField, sortOrder);
    }

    /** 商品详情聚合（商品主表 + SKU + 属性 + 相册图） */
    Map<String, Object> getDetail(Integer productId);

    /**
     * 新增/编辑商品：写主表 + SKU + 属性 + 库存日志，返回商品id
     *
     * @param attrList 属性分组（键 normal/spe/extra，对齐 Tigshop 原版）；为 null 时不改动已有属性
     */
    Integer saveProduct(Product product, List<ProductSku> skuList, Map<String, List<ProductAttrGroupDTO>> attrList, Integer shopId);

    /** 复制商品：复制主表/SKU/属性/相册，返回新商品id */
    Integer copyProduct(Integer productId);

    /** 审核商品 */
    boolean audit(Integer productId, Integer checkStatus, String checkReason);

    /** 移入/移出回收站 */
    boolean setDelete(Integer productId, Integer isDelete);

    /** 批量移入/移出回收站 */
    boolean setDeleteBatch(List<Integer> productIds, Integer isDelete);

    /** 待审核数量 */
    int countWaitingChecked(Integer shopId);

    /** 商品名分词联想 */
    List<String> searchNames(String keyword, Integer limit);

    /** SKU可用性：返回 origin_price/price/stock/promotion */
    Map<String, Object> getProductSkuDetail(Integer productId, Integer skuId);

    /** SKU可用性（整版）：支持会员等级折扣、附加属性加价、营销活动计算 */
    Map<String, Object> getProductSkuDetail(Integer productId, Integer skuId, Integer userId,
                                            String extraAttrIds, boolean excludeActivity);

    /** 按id查SKU */
    ProductSku getSkuById(Integer skuId);
}
