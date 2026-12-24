package com.amy.shopadmin.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * 原版后台管理员表 admin_user：当前仅用于订单导出栏目的持久化（order_export）。
 * Java 后台登录走若依 sys_user，按用户名与 admin_user 对齐（原版 admin_user.username）。
 */
@Mapper
public interface AdminUserMapper {

    /** 读取管理员保存的订单导出栏目 JSON 数组 */
    @Select("select order_export from admin_user where username = #{username} limit 1")
    String selectOrderExport(@Param("username") String username);

    /** 保存管理员订单导出栏目（JSON 数组，字段为 snake_case） */
    @Update("update admin_user set order_export = #{orderExport} where username = #{username}")
    int updateOrderExport(@Param("username") String username, @Param("orderExport") String orderExport);
}
