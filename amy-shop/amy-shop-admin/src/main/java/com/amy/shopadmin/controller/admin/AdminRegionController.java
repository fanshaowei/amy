package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.shopadmin.domain.entity.Region;
import com.amy.shopadmin.mapper.RegionMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 后台地区树：供运费模板等需要选择省/市/区的表单使用，结构与 Tigshop 原版 setting/region/getAllRegionTree 一致 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/region")
public class AdminRegionController {

    private final RegionMapper regionMapper;

    /**
     * 地区树：根节点为省级（level=2），children 依次为市（level=3）、区县（level=4）。
     * 节点字段：regionId / regionName / level / children
     */
    @RequiresPermissions("shop:shippingTpl:query")
    @GetMapping("/tree")
    public R<List<Map<String, Object>>> tree() {
        List<Region> all = regionMapper.selectList(Wrappers.<Region>lambdaQuery()
                .ge(Region::getLevel, 2)
                .orderByAsc(Region::getRegionId));
        Map<Integer, List<Region>> childrenByParent = new LinkedHashMap<>();
        for (Region region : all) {
            childrenByParent.computeIfAbsent(region.getParentId(), k -> new ArrayList<>()).add(region);
        }
        List<Region> roots = new ArrayList<>();
        for (Region region : all) {
            if (region.getLevel() != null && region.getLevel() == 2) {
                roots.add(region);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>(roots.size());
        for (Region root : roots) {
            result.add(toNode(root, childrenByParent));
        }
        return R.ok(result);
    }

    private Map<String, Object> toNode(Region region, Map<Integer, List<Region>> childrenByParent) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("regionId", region.getRegionId());
        node.put("regionName", region.getRegionName());
        node.put("level", region.getLevel());
        List<Region> children = childrenByParent.get(region.getRegionId());
        if (children != null && !children.isEmpty()) {
            List<Map<String, Object>> childNodes = new ArrayList<>(children.size());
            for (Region child : children) {
                childNodes.add(toNode(child, childrenByParent));
            }
            node.put("children", childNodes);
        }
        return node;
    }
}
