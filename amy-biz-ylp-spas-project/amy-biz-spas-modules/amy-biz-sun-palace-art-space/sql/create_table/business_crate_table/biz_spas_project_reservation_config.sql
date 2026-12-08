
create table biz_spas_project_reservation_config
(
    config_id           bigint auto_increment comment '配置ID'
        primary key,
    project_id          bigint                  not null comment '项目ID',
    start_time          char(8)                 not null comment '时段开始时间（HH:mm:ss），每天生效',
    end_time            char(8)                 not null comment '时段结束时间（HH:mm:ss，不含，左闭右开）',
    reservation_enabled tinyint(1)  default 1   not null comment '是否可预约（1=可预约 0=不可预约）',
    del_flag            char        default '0' not null comment '删除标志（0代表存在 1代表删除）',
    create_by           varchar(64) default ''  null comment '创建者',
    create_time         datetime                null comment '创建时间',
    update_by           varchar(64) default ''  null comment '更新者',
    update_time         datetime                null comment '更新时间',
    remark              varchar(500)            null comment '备注',
    constraint uk_project_time
        unique (project_id, start_time, end_time, del_flag),
    constraint chk_config_time_range
        check (`start_time` < `end_time`)
)
    comment '项目预约时段配置表';

