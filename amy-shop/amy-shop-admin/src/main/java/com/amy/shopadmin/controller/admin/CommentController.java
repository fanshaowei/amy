package com.amy.shopadmin.controller.admin;

import com.amy.common.core.domain.R;
import com.amy.common.core.web.controller.BaseController;
import com.amy.common.core.web.page.PageDomain;
import com.amy.common.core.web.page.TableDataInfo;
import com.amy.common.core.web.page.TableSupport;
import com.amy.common.log.annotation.Log;
import com.amy.common.log.enums.BusinessType;
import com.amy.common.security.annotation.RequiresPermissions;
import com.amy.common.security.utils.SecurityUtils;
import com.amy.shopadmin.domain.entity.Comment;
import com.amy.shopadmin.domain.entity.Product;
import com.amy.shopadmin.mapper.CommentMapper;
import com.amy.shopadmin.mapper.ProductMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 后台商品评价/评论晒单（对齐 Tigshop product/comment） */
@RequiredArgsConstructor
@RestController
@RequestMapping("/shop/comment")
public class CommentController extends BaseController {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "commentId", "comment_id",
            "addTime", "add_time",
            "commentRank", "comment_rank",
            "sortOrder", "sort_order",
            "isTop", "is_top",
            "isRecommend", "is_recommend"
    );

    private final CommentMapper commentMapper;
    private final ProductMapper productMapper;

    @RequiresPermissions("shop:comment:list")
    @GetMapping("/list")
    public R<TableDataInfo> list(@RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "-1") Integer isShowed,
                                 @RequestParam(required = false) Integer productId,
                                 @RequestParam(required = false) Integer shopId,
                                 @RequestParam(required = false) Integer status,
                                 @RequestParam(required = false) String sortField,
                                 @RequestParam(required = false) String sortOrder) {
        PageDomain pd = TableSupport.buildPageRequest();
        Page<Comment> page = new Page<>(pd.getPageNum(), pd.getPageSize());
        QueryWrapper<Comment> qw = new QueryWrapper<>();
        // 只展示主评价；管理员回复通过 parent_id 关联返回
        qw.eq("parent_id", 0);
        if (keyword != null && !keyword.trim().isEmpty()) {
            qw.like("content", keyword.trim());
        }
        if (isShowed != null && isShowed >= 0) {
            qw.eq("is_showed", isShowed);
        }
        if (productId != null && productId > 0) {
            qw.eq("product_id", productId);
        }
        if (shopId != null && shopId >= 0) {
            qw.eq("shop_id", shopId);
        }
        if (status != null && status >= 0) {
            qw.eq("status", status);
        }
        String column = sortField == null ? null : SORT_COLUMNS.get(sortField);
        if (column != null) {
            boolean asc = "asc".equalsIgnoreCase(sortOrder) || "ascend".equalsIgnoreCase(sortOrder);
            qw.orderBy(true, asc, column);
        } else {
            qw.orderByDesc("comment_id");
        }
        Page<Comment> result = commentMapper.selectPage(page, qw);
        enrich(result.getRecords());
        return R.ok(new TableDataInfo(result.getRecords(), (int) result.getTotal()));
    }

    @RequiresPermissions("shop:comment:query")
    @GetMapping("/detail")
    public R<Comment> detail(@RequestParam Integer id) {
        Comment comment = id == null ? null : commentMapper.selectById(id);
        if (comment == null) {
            return R.fail("评论晒单不存在");
        }
        enrich(new ArrayList<>(List.of(comment)));
        return R.ok(comment);
    }

    @RequiresPermissions("shop:comment:add")
    @Log(title = "商品评价", businessType = BusinessType.INSERT)
    @PostMapping("/create")
    public R<Boolean> create(@RequestBody Comment comment) {
        String check = validate(comment);
        if (check != null) {
            return R.fail(check);
        }
        comment.setCommentId(null);
        comment.setParentId(0);
        if (comment.getUserId() == null) {
            comment.setUserId(0);
        }
        if (comment.getOrderId() == null) {
            comment.setOrderId(0);
        }
        if (comment.getOrderItemId() == null) {
            comment.setOrderItemId(0);
        }
        if (comment.getAddTime() == null || comment.getAddTime() <= 0) {
            comment.setAddTime(nowSeconds());
        }
        if (comment.getSortOrder() == null) {
            comment.setSortOrder(50);
        }
        if (comment.getIsRecommend() == null) {
            comment.setIsRecommend(0);
        }
        if (comment.getIsTop() == null) {
            comment.setIsTop(0);
        }
        comment.setIsShowed(hasShowPics(comment.getShowPics()) ? 1 : 0);
        if (comment.getCommentTag() == null || comment.getCommentTag().trim().isEmpty()) {
            comment.setCommentTag("[]");
        }
        if (comment.getShowPics() == null || comment.getShowPics().trim().isEmpty()) {
            comment.setShowPics("[]");
        }
        applyProductShop(comment);
        return R.ok(commentMapper.insert(comment) > 0);
    }

    @RequiresPermissions("shop:comment:edit")
    @Log(title = "商品评价", businessType = BusinessType.UPDATE)
    @PostMapping("/update")
    public R<Boolean> update(@RequestBody Comment comment) {
        if (comment.getCommentId() == null) {
            return R.fail("#id错误");
        }
        Comment existing = commentMapper.selectById(comment.getCommentId());
        if (existing == null) {
            return R.fail("评论晒单不存在");
        }
        String check = validate(comment);
        if (check != null) {
            return R.fail(check);
        }
        Comment update = new Comment();
        update.setCommentId(comment.getCommentId());
        update.setProductId(comment.getProductId());
        update.setUsername(comment.getUsername());
        update.setAvatar(comment.getAvatar());
        update.setCommentRank(comment.getCommentRank());
        update.setCommentTag(comment.getCommentTag() == null ? "[]" : comment.getCommentTag());
        update.setContent(comment.getContent());
        update.setAddTime(comment.getAddTime());
        update.setShowPics(comment.getShowPics() == null ? "[]" : comment.getShowPics());
        update.setSortOrder(comment.getSortOrder());
        update.setIsRecommend(comment.getIsRecommend());
        update.setIsTop(comment.getIsTop());
        update.setIsShowed(hasShowPics(comment.getShowPics()) ? 1 : 0);
        if (comment.getProductId() != null && comment.getProductId() > 0
                && !Objects.equals(comment.getProductId(), existing.getProductId())) {
            Product product = productMapper.selectById(comment.getProductId());
            if (product != null) {
                update.setShopId(product.getShopId());
            }
        }
        return R.ok(commentMapper.updateById(update) > 0);
    }

    @RequiresPermissions("shop:comment:edit")
    @Log(title = "商品评价", businessType = BusinessType.UPDATE)
    @PostMapping("/updateField")
    public R<Boolean> updateField(@RequestParam Integer id, @RequestParam String field,
                                  @RequestParam String val) {
        if (id == null || id <= 0) {
            return R.fail("#id错误");
        }
        Comment update = new Comment();
        update.setCommentId(id);
        try {
            switch (field) {
                case "is_recommend", "isRecommend" -> update.setIsRecommend(Integer.parseInt(val));
                case "is_top", "isTop" -> update.setIsTop(Integer.parseInt(val));
                case "sort_order", "sortOrder" -> update.setSortOrder(Integer.parseInt(val));
                case "comment_rank", "commentRank" -> {
                    int rank = Integer.parseInt(val);
                    if (rank < 1 || rank > 5) {
                        return R.fail("评论等级需在 1-5 星之间");
                    }
                    update.setCommentRank(rank);
                }
                default -> {
                    return R.fail("#field 错误");
                }
            }
        } catch (NumberFormatException e) {
            return R.fail("val 参数错误");
        }
        return R.ok(commentMapper.updateById(update) > 0);
    }

    @RequiresPermissions("shop:comment:edit")
    @Log(title = "商品评价", businessType = BusinessType.UPDATE)
    @PostMapping("/replyComment")
    public R<Boolean> replyComment(@RequestBody Map<String, Object> body) {
        Integer commentId = toInteger(body.get("commentId"));
        if (commentId == null) {
            commentId = toInteger(body.get("id"));
        }
        if (commentId == null || commentId <= 0) {
            return R.fail("#id错误");
        }
        String content = body.get("content") == null ? "" : String.valueOf(body.get("content")).trim();
        if (content.isEmpty()) {
            return R.fail("回复内容不能为空");
        }
        Comment parent = commentMapper.selectById(commentId);
        if (parent == null) {
            return R.fail("评论晒单不存在");
        }
        Comment existingReply = commentMapper.selectOne(Wrappers.<Comment>lambdaQuery()
                .eq(Comment::getParentId, commentId)
                .last("limit 1"));
        String username = SecurityUtils.getUsername();
        Long uid = SecurityUtils.getUserId();
        Comment reply = new Comment();
        reply.setUsername(username == null ? "" : username);
        reply.setContent(content);
        reply.setAddTime(nowSeconds());
        if (existingReply != null) {
            reply.setCommentId(existingReply.getCommentId());
            commentMapper.updateById(reply);
        } else {
            reply.setParentId(commentId);
            reply.setUserId(uid == null ? 0 : uid.intValue());
            reply.setAvatar("");
            reply.setProductId(0);
            reply.setOrderId(0);
            reply.setOrderItemId(0);
            reply.setCommentRank(0);
            reply.setCommentTag("[]");
            reply.setShowPics("[]");
            reply.setStatus(1);
            reply.setSortOrder(50);
            reply.setIsRecommend(0);
            reply.setIsTop(0);
            reply.setIsShowed(0);
            commentMapper.insert(reply);
        }
        Comment status = new Comment();
        status.setCommentId(commentId);
        status.setStatus(1);
        commentMapper.updateById(status);
        return R.ok(true);
    }

    @RequiresPermissions("shop:comment:remove")
    @Log(title = "商品评价", businessType = BusinessType.DELETE)
    @PostMapping("/del")
    public R<Boolean> del(@RequestParam Integer id) {
        if (id == null || id <= 0) {
            return R.fail("#id错误");
        }
        return R.ok(commentMapper.deleteById(id) > 0);
    }

    @RequiresPermissions("shop:comment:remove")
    @Log(title = "商品评价", businessType = BusinessType.DELETE)
    @PostMapping("/batch")
    public R<Boolean> batch(@RequestParam List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return R.fail("未选择项目");
        }
        return R.ok(commentMapper.deleteBatchIds(ids) > 0);
    }

    private String validate(Comment comment) {
        if (comment.getUsername() == null || comment.getUsername().trim().isEmpty()) {
            return "会员名称不能为空";
        }
        if (comment.getContent() == null || comment.getContent().trim().isEmpty()) {
            return "评论内容不能为空";
        }
        if (comment.getContent().length() > 500) {
            return "评论内容最多500个字符";
        }
        if (comment.getCommentRank() != null && (comment.getCommentRank() < 1 || comment.getCommentRank() > 5)) {
            return "评论等级需在 1-5 星之间";
        }
        return null;
    }

    /** 关联商品名称、缩略图与管理员回复 */
    private void enrich(List<Comment> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        Set<Integer> productIds = new HashSet<>();
        List<Integer> commentIds = new ArrayList<>();
        for (Comment c : records) {
            if (c.getProductId() != null && c.getProductId() > 0) {
                productIds.add(c.getProductId());
            }
            if (c.getCommentId() != null) {
                commentIds.add(c.getCommentId());
            }
        }
        Map<Integer, Product> productMap = new HashMap<>();
        if (!productIds.isEmpty()) {
            for (Product p : productMapper.selectBatchIds(productIds)) {
                productMap.put(p.getProductId(), p);
            }
        }
        Map<Integer, Comment> replyMap = new HashMap<>();
        if (!commentIds.isEmpty()) {
            List<Comment> replies = commentMapper.selectList(Wrappers.<Comment>lambdaQuery()
                    .in(Comment::getParentId, commentIds)
                    .orderByAsc(Comment::getCommentId));
            for (Comment r : replies) {
                replyMap.putIfAbsent(r.getParentId(), r);
            }
        }
        for (Comment c : records) {
            Product p = productMap.get(c.getProductId());
            if (p != null) {
                c.setProductName(p.getProductName());
                c.setPicThumb(p.getPicThumb());
                c.setProductSn(p.getProductSn());
            }
            Comment r = replyMap.get(c.getCommentId());
            if (r != null) {
                Map<String, Object> reply = new LinkedHashMap<>();
                reply.put("commentId", r.getCommentId());
                reply.put("userId", r.getUserId());
                reply.put("username", r.getUsername());
                reply.put("content", r.getContent());
                reply.put("addTime", r.getAddTime());
                reply.put("parentId", r.getParentId());
                c.setReply(reply);
            }
        }
    }

    private void applyProductShop(Comment comment) {
        Integer shopId = null;
        if (comment.getProductId() != null && comment.getProductId() > 0) {
            Product product = productMapper.selectById(comment.getProductId());
            if (product != null) {
                shopId = product.getShopId();
            }
        }
        comment.setShopId(shopId == null ? 0 : shopId);
    }

    private static boolean hasShowPics(String showPics) {
        if (showPics == null) {
            return false;
        }
        String value = showPics.trim();
        return !value.isEmpty() && !"[]".equals(value) && !"null".equalsIgnoreCase(value);
    }

    private static Integer toInteger(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int nowSeconds() {
        return (int) (System.currentTimeMillis() / 1000);
    }
}
