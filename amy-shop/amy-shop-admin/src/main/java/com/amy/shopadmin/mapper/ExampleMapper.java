package com.amy.shopadmin.mapper;

import com.amy.shopadmin.domain.entity.Example;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 示例 数据层（双模式样板）
 *
 * <p><b>简单 CRUD</b>（insert/selectById/updateById/deleteByIds 等）由 MyBatis-Plus 的
 * {@link BaseMapper} 直接提供，无需写 SQL、无需 XML。
 *
 * <p><b>复杂查询</b>（多条件拼装 + 模糊搜索 + 排序 + 分页）走自定义方法 + XML 实现，
 * 第一个参数为 MP 的 {@link Page}，由分页拦截器自动改写 SQL 完成 count + limit，
 * XML 中<b>不要</b>手写 limit。
 *
 * @author amy
 */
@Mapper
public interface ExampleMapper extends BaseMapper<Example> {

    /**
     * 分页查询（复杂条件 → MyBatis XML）
     *
     * @param page   分页对象（返回时填充 total/records）
     * @param entity 查询条件
     * @return 分页结果
     */
    IPage<Example> selectExampleList(@Param("page") Page<Example> page,
                                     @Param("entity") Example entity);

    /**
     * 不分页查询全部（导出用，→ MyBatis XML）
     *
     * @param entity 查询条件
     * @return 集合
     */
    List<Example> selectExampleExportList(@Param("entity") Example entity);
}
