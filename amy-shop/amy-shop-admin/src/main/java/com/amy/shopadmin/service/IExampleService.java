package com.amy.shopadmin.service;

import com.amy.shopadmin.domain.entity.Example;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.IService;

import java.util.List;

/**
 * 示例 服务层（MyBatis-Plus 模式）
 *
 * <p>通用 CRUD 由 {@link IService} 继承提供；仅自定义「带条件的分页列表」与「导出列表」
 * 两个方法（复杂 SQL 走 XML）。
 *
 * @author amy
 */
public interface IExampleService extends IService<Example> {

    /** 分页查询（模糊搜索 + 条件过滤 + 排序） */
    IPage<Example> selectExampleList(Page<Example> page, Example entity);

    /** 不分页查询全部（导出用） */
    List<Example> selectExampleExportList(Example entity);

    /** 批量删除（Tigshop example 表无逻辑删除列，走物理删除） */
    boolean removeExamplesByIds(Long[] ids);
}
