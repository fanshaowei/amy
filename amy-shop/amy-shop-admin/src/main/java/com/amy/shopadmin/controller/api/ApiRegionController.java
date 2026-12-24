package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.domain.entity.Region;
import com.amy.shopadmin.mapper.RegionMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 会员端地区选择接口：对齐 Tigshop PHP {@code api/sys/region/getRegion}。
 *
 * <p>uniapp 组件 {@code components/region/selectRegion.vue} 逐级加载省市区：
 * 传入已选地区 ID 串（如 {@code 110000,110100}），返回每一级可选地区列表的数组
 * {@code [[{regionId,regionName,level}...], ...]}；空串时按默认国家层级返回。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/sys/region")
public class ApiRegionController {

    private final RegionMapper regionMapper;

    /** 获取地区（按已选 ID 逐级返回下级列表） */
    @GetMapping("/getRegion")
    public R<List<List<Map<String, Object>>>> getRegion(
            @RequestParam(value = "regionIds", required = false) String regionIds,
            @RequestParam(value = "region_ids", required = false) String regionIdsSnake) {
        String raw = regionIds != null ? regionIds : (regionIdsSnake != null ? regionIdsSnake : "");
        String[] tokens = raw.split(",", -1);

        // 对齐 PHP RegionService::getRegionByIds：
        // 若传了首个地区 ID，则先查其父级作为起始层级；空串则交由下面空 token（parent_id=0）处理。
        List<Integer> parentIds = new ArrayList<>();
        String firstToken = tokens.length > 0 ? tokens[0].trim() : "";
        if (!firstToken.isEmpty()) {
            Integer firstId = parseInt(firstToken);
            if (firstId != null) {
                Region first = regionMapper.selectById(firstId);
                if (first != null && first.getParentId() != null) {
                    parentIds.add(first.getParentId());
                }
            }
        }

        for (String token : tokens) {
            String t = token.trim();
            if (t.isEmpty()) {
                // PHP where('parent_id', '')：MySQL 数值比较等同 parent_id = 0
                parentIds.add(0);
                continue;
            }
            Integer id = parseInt(t);
            if (id != null) parentIds.add(id);
        }

        List<List<Map<String, Object>>> result = new ArrayList<>();
        for (Integer parentId : parentIds) {
            List<Region> children = regionMapper.selectList(Wrappers.<Region>lambdaQuery()
                    .select(Region::getRegionId, Region::getRegionName, Region::getLevel)
                    .eq(Region::getParentId, parentId)
                    .orderByAsc(Region::getRegionId));
            if (children == null || children.isEmpty()) continue;
            List<Map<String, Object>> level = new ArrayList<>(children.size());
            for (Region r : children) {
                Map<String, Object> node = new LinkedHashMap<>();
                node.put("regionId", r.getRegionId());
                node.put("regionName", r.getRegionName());
                node.put("level", r.getLevel());
                level.add(node);
            }
            result.add(level);
        }
        return R.ok(result);
    }

    private static Integer parseInt(String s) {
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
