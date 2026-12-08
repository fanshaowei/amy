package com.amy.sunpalaceartspace.domain.entity;

import com.amy.common.core.annotation.Excel;
import com.amy.common.core.annotation.Excel.ColumnType;
import com.amy.common.core.web.domain.BaseEntity;
import com.amy.sunpalaceartspace.enums.ReservationOrderStatus;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 预约订单对象 biz_spas_reservation_order
 *
 * @Description 管理每个预约订单（单号、预约项目、预约人信息、预约时间、状态等）
 * @Author fantasyfan
 * @Date 2026-09-13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_spas_reservation_order")
public class ReservationOrder extends BaseEntity {
    private static final long serialVersionUID = 1L;

    /** 预约订单ID */
    @Excel(name = "预约订单ID", cellType = ColumnType.NUMERIC)
    @TableId(type = IdType.AUTO)
    private Long reservationOrderId;

    /** 预约单号（根据预约时间生成，如 202609131210095112） */
    @Excel(name = "预约单号")
    @NotBlank(message = "预约单号不能为空")
    @Size(min = 0, max = 32, message = "预约单号长度不能超过32个字符")
    private String reservationNum;

    /** 预约项目ID */
    @Excel(name = "项目ID", cellType = ColumnType.NUMERIC)
    @NotNull(message = "预约项目不能为空")
    private Long projectId;

    /**
     * 预约项目名称（<b>非订单表字段</b>，仅作列表/导出的查询条件）。
     *
     * <p>Mapper 的 {@code @Param("entity")} 传的是本实体，XML 里需要 {@code entity.projectName}
     * 才能拼出项目名称模糊条件。必须标注 {@code exist = false}，否则 MP 的 insert/update
     * 会把 project_name 当成订单表列写进 SQL，直接报 Unknown column。</p>
     */
    @TableField(exist = false)
    private String projectName;

    /** 预约会员ID（关联 biz_spas_reservation_user.reservation_user_id；可空表示匿名预约） */
    @Excel(name = "会员ID", cellType = ColumnType.NUMERIC)
    private Long reservationUserId;

    /** 预约人姓名 */
    @Excel(name = "姓名")
    @NotBlank(message = "姓名不能为空")
    @Size(min = 0, max = 50, message = "姓名长度不能超过50个字符")
    private String name;

    /** 联系电话 */
    @Excel(name = "电话")
    @NotBlank(message = "联系电话不能为空")
    @Size(min = 0, max = 11, message = "联系电话长度不能超过11个字符")
    private String phone;

    /** {@link com.amy.sunpalaceartspace.enums.IdType }证件类型编码（1身份证 2护照 3港澳通行证 4台湾通行证 5军官证） */
    @Excel(name = "证件类型", readConverterExp = "1=身份证,2=护照,3=港澳通行证,4=台湾通行证,5=军官证")
    @NotNull(message = "证件类型不能为空")
    private Integer idType;

    /** 证件号码 */
    @Excel(name = "证件号码")
    @NotBlank(message = "证件号码不能为空")
    @Size(min = 0, max = 50, message = "证件号码长度不能超过50个字符")
    private String idNum;

    /** 预约人数（含预约人本人） */
    @Excel(name = "人数", cellType = ColumnType.NUMERIC)
    private Integer guestsNum;

    /** 预约时间 */
    @Excel(name = "预约时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date reservationTime;

    /**
     * 预约状态码（业务值用 {@link ReservationOrderStatus}）
     * <p>0待核销 1已核销 2已过期 3已取消</p>
     */
    @Excel(name = "状态", readConverterExp = "-1=预约失败,0=待核销,1=已核销,2=已过期,3=已取消,4=预约中")
    @TableField("reservation_status")
    private Integer reservationStatus;

    /**
     * 预约状态说明。
     */
    @Excel(name = "状态说明")
    @TableField("status_msg")
    private String statusMsg;

    /** 核销人员 */
    @Excel(name = "核销人员")
    private String verifyBy;

    /** 核销时间 */
    @Excel(name = "核销时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date verifyTime;

    /** 取消时间 */
    @Excel(name = "取消时间", width = 30, dateFormat = "yyyy-MM-dd HH:mm:ss")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date cancelTime;

    /**
     * 预约随行人身份信息（JSON 字符串）。
     */
    @Excel(name = "随行人信息")
    @TableField(value = "comp_users")
    private String compUsers;

    /**
     * 订单来源（业务值用 {@link com.amy.sunpalaceartspace.enums.OrderSource}）
     * <p>1小程序预约 2后台手动添加；由服务端创建订单时写入，不接收前端传值。</p>
     */
    @Excel(name = "订单来源", readConverterExp = "1=小程序预约,2=后台手动添加")
    @TableField("order_source")
    private Integer orderSource;
}
