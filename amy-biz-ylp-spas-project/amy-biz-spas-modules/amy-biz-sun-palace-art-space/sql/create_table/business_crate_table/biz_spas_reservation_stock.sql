
create table biz_spas_reservation_stock
(
    reservation_stock_id bigint auto_increment comment '库存id'
        primary key,
    project_id           bigint                  not null comment '项目id',
    reservation_time     datetime                not null comment '预约时间,eg:2026-09-28 09:30:00',
    reservation_count    int         default 0   not null comment '可预约总容量(每时段名额,如20)',
    release_count        int         default 0   not null comment '已放号数量(分批释放累计,0~reservation_count)',
    reserved_count       int         default 0   not null comment '已预约数量',
    batch1_released      tinyint(1)  default 0   not null comment '批次1是否已放号(12:00第一批,每时段+10)',
    batch2_released      tinyint(1)  default 0   not null comment '批次2是否已放号(00:00第二批,补足至满)',
    status               tinyint(1)  default 1   not null comment '库存状态(0=失效 1=有效可预约 2手动设置不可预约) ',
    sold_out_time        datetime                null comment '本批次售罄时间(已放号全部约完时写,下次放号清空)',
    del_flag             char        default '0' not null comment '删除标志（0代表存在 1代表删除）',
    create_by            varchar(64) default ''  null comment '创建者',
    create_time          datetime                null comment '创建时间',
    update_by            varchar(64) default ''  null comment '更新者',
    update_time          datetime                null comment '更新时间',
    remark               varchar(500)            null comment '备注',
    constraint uk_project_time
        unique (project_id, reservation_time)
)
    comment '预约库存表';

create index idx_project_id
    on biz_spas_reservation_stock (project_id);

create index idx_reservation_time
    on biz_spas_reservation_stock (reservation_time);

create index idx_status
    on biz_spas_reservation_stock (status);

create index idx_stock_del_status_time
    on biz_spas_reservation_stock (del_flag, status, reservation_time);

