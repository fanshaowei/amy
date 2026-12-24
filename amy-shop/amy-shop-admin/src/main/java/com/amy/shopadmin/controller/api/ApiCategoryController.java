package com.amy.shopadmin.controller.api;

import com.amy.common.core.domain.R;
import com.amy.shopadmin.domain.entity.Category;
import com.amy.shopadmin.service.ICategoryService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 前台商品分类（uniapp）：对齐 /category/category/*。
 *
 * <p>原版 CategoryService::catList 返回 is_show=1 的分类树（字段 category_id/category_name/parent_id/category_pic
 * + children）；Category::all 取 parent_id=0 的树，Category::list?id 取指定父级下的子树（无子级返回 []）；
 * Category::parentTree 返回从根到当前分类的父级链，每个节点带 cat_list（同级的可见分类）。</p>
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/category/category")
public class ApiCategoryController {

    private final ICategoryService categoryService;

    /** 所有分类 /category/category/all：根级分类树 */
    @GetMapping("/all")
    public R<List<Map<String, Object>>> all() {
        TreeData tree = buildTree();
        return R.ok(tree.childrenOf(0));
    }

    /** 指定上级下的分类 /category/category/list：返回该分类子级树，无子级返回 [] */
    @GetMapping("/list")
    public R<List<Map<String, Object>>> list(@RequestParam(required = false, defaultValue = "0") Integer id) {
        TreeData tree = buildTree();
        return R.ok(tree.childrenOf(id));
    }

    /** 父级分类链 /category/category/parentTree：根→当前分类，每个节点附带同级 catList */
    @GetMapping("/parentTree")
    public R<List<Map<String, Object>>> parentTree(@RequestParam(required = false, defaultValue = "0") Integer id) {
        List<Category> allShow = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1)
                .orderByAsc(Category::getCategoryId));
        Map<Integer, List<Map<String, Object>>> siblingsByParent = new LinkedHashMap<>();
        for (Category row : allShow) {
            Map<String, Object> item = simpleNode(row);
            siblingsByParent.computeIfAbsent(row.getParentId() == null ? 0 : row.getParentId(), k -> new ArrayList<>())
                    .add(item);
        }

        List<Category> chain = new ArrayList<>();
        Integer current = id;
        int guard = 0;
        while (current != null && current > 0 && guard++ < 6) {
            Category row = categoryService.getById(current);
            if (row == null) break;
            chain.add(row);
            current = row.getParentId();
        }
        Collections.reverse(chain);

        List<Map<String, Object>> result = new ArrayList<>(chain.size());
        for (Category row : chain) {
            Map<String, Object> node = simpleNode(row);
            node.put("cat_list", siblingsByParent.getOrDefault(
                    row.getParentId() == null ? 0 : row.getParentId(), new ArrayList<>()));
            result.add(node);
        }
        return R.ok(result);
    }

    /** 热门分类 /category/category/hot：is_hot=1、is_show=1，sort_order desc limit 20 */
    @GetMapping("/hot")
    public R<List<Category>> hot() {
        return R.ok(categoryService.listAllHot());
    }

    private TreeData buildTree() {
        // 对齐 catList：where is_show=1，order by parent_id, sort_order asc, category_id asc
        List<Category> rows = categoryService.list(new LambdaQueryWrapper<Category>()
                .eq(Category::getIsShow, 1)
                .orderByAsc(Category::getParentId)
                .orderByAsc(Category::getSortOrder)
                .orderByAsc(Category::getCategoryId));
        TreeData tree = new TreeData();
        for (Category row : rows) {
            Map<String, Object> node = simpleNode(row);
            node.put("children", new ArrayList<Map<String, Object>>());
            tree.nodes.put(row.getCategoryId(), node);
        }
        for (Category row : rows) {
            Map<String, Object> node = tree.nodes.get(row.getCategoryId());
            Integer parentId = row.getParentId();
            Map<String, Object> parent = parentId == null ? null : tree.nodes.get(parentId);
            if (parent != null && !parentId.equals(row.getCategoryId())) {
                children(parent).add(node);
            } else {
                tree.roots.add(node);
            }
        }
        return tree;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> children(Map<String, Object> node) {
        Object value = node.get("children");
        if (value instanceof List<?> list) return (List<Map<String, Object>>) list;
        List<Map<String, Object>> created = new ArrayList<>();
        node.put("children", created);
        return created;
    }

    private static Map<String, Object> simpleNode(Category row) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("category_id", row.getCategoryId());
        node.put("category_name", row.getCategoryName());
        node.put("parent_id", row.getParentId());
        node.put("category_pic", row.getCategoryPic());
        return node;
    }

    /** 与 xmsbGetDataTree 一致：以 first_parent 为父节点的树（不足时为 []） */
    private static class TreeData {
        final Map<Integer, Map<String, Object>> nodes = new LinkedHashMap<>();
        final List<Map<String, Object>> roots = new ArrayList<>();

        List<Map<String, Object>> childrenOf(Integer parentId) {
            if (parentId == null || parentId == 0) return roots;
            Map<String, Object> node = nodes.get(parentId);
            if (node == null) return new ArrayList<>();
            return children(node);
        }
    }
}
