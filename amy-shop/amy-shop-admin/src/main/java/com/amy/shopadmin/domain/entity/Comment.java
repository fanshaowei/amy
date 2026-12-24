package com.amy.shopadmin.domain.entity;

import com.amy.shopadmin.domain.base.ShopBaseEntity;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Map;

/** 商品评价/评论晒单 tigshop.comment */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("comment")
public class Comment extends ShopBaseEntity {

    @TableId(type = IdType.AUTO)
    private Integer commentId;
    private Integer userId;
    private String username;
    private String avatar;
    private Integer productId;
    private Integer orderId;
    private Integer orderItemId;
    /** 星级，5 代表 5 星 */
    private Integer commentRank;
    private String content;
    private Integer addTime;
    /** 0 待审核 1 审核通过 2 无效 */
    private Integer status;
    /** 0 为评价，>0 为回复（值为被回复的 comment_id） */
    private Integer parentId;
    private Integer usefull;
    private Integer useless;
    /** [JSON] 标签数组 */
    private String commentTag;
    /** [JSON] 晒单图片 [{pic_thumb,pic_url}] */
    private String showPics;
    /** 1 推荐 0 否 */
    private Integer isRecommend;
    /** 1 置顶 0 否 */
    private Integer isTop;
    /** 1 有晒单 0 无 */
    private Integer isShowed;
    /** 1 系统默认评价 0 否 */
    private Integer isDefault;
    private Integer sortOrder;
    private Integer shopId;

    /** 列表展示用：关联商品名称（非表字段） */
    @TableField(exist = false)
    private String productName;
    /** 列表展示用：关联商品缩略图（非表字段，资源 key） */
    @TableField(exist = false)
    private String picThumb;
    /** 列表展示用：关联商品编号（非表字段） */
    @TableField(exist = false)
    private String productSn;
    /** 列表/详情展示用：管理员回复（非表字段） */
    @TableField(exist = false)
    private Map<String, Object> reply;
}
