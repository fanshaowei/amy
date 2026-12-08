package com.amy.sunpalaceartspace.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 小程序主题配置 数据层（直接读写若依系统参数表 sys_config）
 *
 * <p>小程序主题只维护 {@code spas.mini.style} 这一个参数键，因此不为系统表单独建实体、
 * 不继承 BaseMapper；SQL 统一放在 {@code mapper/sunpalaceartspace/MiniStyleConfigMapper.xml}，
 * 与本模块其余 Mapper 保持一致。</p>
 *
 * <p>sys_config 属若依系统表：没有 del_flag，config_key 也没有唯一索引，
 * 所以新增/更新是「selectConfigId 判存在 → updateConfigValue 或 insertConfig」两步。</p>
 *
 * @author amy
 */
@Mapper
public interface MiniStyleConfigMapper {
    /**
     * 按参数键读取参数值。
     *
     * @param configKey 参数键（如 spas.mini.style）
     * @return 参数值 JSON 字符串，不存在返回 null
     */
    String selectConfigValue(@Param("configKey") String configKey);

    /**
     * 按参数键读取主键，用于判断该键是否已存在。
     *
     * @param configKey 参数键
     * @return 配置ID，不存在返回 null
     */
    Long selectConfigId(@Param("configKey") String configKey);

    /**
     * 更新指定配置项的参数值。
     *
     * @param configId    配置ID
     * @param configValue 新的参数值（JSON 字符串）
     * @param updateBy    更新人
     * @return 影响行数
     */
    int updateConfigValue(@Param("configId") Long configId,
                          @Param("configValue") String configValue,
                          @Param("updateBy") String updateBy);

    /**
     * 新增配置项（配置键不存在时使用）。
     *
     * @param configKey   参数键
     * @param configValue 参数值（JSON 字符串）
     * @param updateBy    创建人
     * @return 影响行数
     */
    int insertConfig(@Param("configKey") String configKey,
                     @Param("configValue") String configValue,
                     @Param("updateBy") String updateBy);
}
