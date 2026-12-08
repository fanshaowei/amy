package com.amy.sunpalaceartspace.domain.resp.mina;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.util.Date;

/**
 * 小程序公告列表项（不含正文，避免列表接口拉大字段）
 *
 * @author amy
 */
@Builder
@Data
public class MinaNoticeItemResp {
    /** 公告ID */
    private Long noticeId;

    /** 公告标题 */
    private String noticeTitle;

    /** 公告类型（1通知 2公告） */
    private String noticeType;

    /** 封面图资源 key（未设置时为 null，小程序端负责解析展示地址） */
    private String coverImage;

    /** 是否在小程序首页轮播显示标题（0否 1是） */
    private String showTitle;

    /** 发布时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
}
