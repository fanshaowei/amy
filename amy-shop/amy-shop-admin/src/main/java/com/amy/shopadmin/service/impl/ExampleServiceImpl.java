package com.amy.shopadmin.service.impl;

import com.amy.shopadmin.domain.entity.Example;
import com.amy.shopadmin.mapper.ExampleMapper;
import com.amy.shopadmin.service.IExampleService;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 示例 服务层实现（MyBatis-Plus 模式）
 *
 * <p>简单 CRUD 直接继承 {@link ServiceImpl}（baseMapper.save / getById / updateById / removeByIds 等）；
 * 复杂列表委托 baseMapper 的自定义 XML 方法。
 *
 * @author amy
 */
@RequiredArgsConstructor
@Service
public class ExampleServiceImpl extends ServiceImpl<ExampleMapper, Example> implements IExampleService {

    @Override
    public IPage<Example> selectExampleList(Page<Example> page, Example entity) {
        return baseMapper.selectExampleList(page, entity);
    }

    @Override
    public List<Example> selectExampleExportList(Example entity) {
        return baseMapper.selectExampleExportList(entity);
    }

    @Override
    public boolean removeExamplesByIds(Long[] ids) {
        return removeByIds(Arrays.asList(ids));
    }
}
