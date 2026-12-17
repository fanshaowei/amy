package com.amy.sunpalaceartspace.domain.vo;

import java.util.Date;

import com.amy.common.core.annotation.Excel;
import com.amy.common.core.annotation.Excel.ColumnType;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

/**
 * 用户身份信息视图对象 UserIdentityVO
 *
 * @author fantasyfan
 * @date 2026-09-13
 */
@Data
public class UserIdentityVO {

    /** 记录ID */
    @Excel(name = "记录ID", cellType = ColumnType.NUMERIC)
    private Long userIdentityId;

    /** 所属会员ID（关联 biz_spas_reservation_user.reservation_user_id；可空表示未绑定会员/随行人员） */
    @Excel(name = "会员ID", cellType = ColumnType.NUMERIC)
    private Long reservationUserId;

    /** 用户姓名 */
    @Excel(name = "姓名")
    private String name;

    /** 证件类型编码（1身份证 2护照 3港澳通行证 4台湾通行证 5军官证，与 IdType 枚举一致） */
    @Excel(name = "证件类型", readConverterExp = "1=身份证,2=护照,3=港澳通行证,4=台湾通行证,5=军官证")
    private Integer idType;

    /** 证件号码 */
    @Excel(name = "证件号码")
    private String idNum;

    /** 性别（0女 1男） */
    @Excel(name = "性别", readConverterExp = "0=女,1=男")
    private Integer gender;

    /** 手机号码 */
    @Excel(name = "手机号码")
    private String phone;

    /** 是否跟随者（随行人）：0=否，1=是 */
    @Excel(name = "是否跟随者")
    private Boolean isFollower;

    /** 创建时间 */
    @Excel(name = "创建时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;
}
