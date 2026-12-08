
create table biz_spas_projects
(
    project_id                     bigint auto_increment comment '项目ID'
        primary key,
    project_name                   varchar(100)            not null comment '项目名称',
    cover_art_url                  varchar(255)            not null comment '封面图URL（200*200）',
    cut_off_time                   char(8)                 null comment '每日可预约截止时间（HH:mm:ss），过了该时间只能预约第二天的',
    reservation_stay_second        int                     null comment '预约停留秒数（用户在预约界面可停留的时长）',
    reservation_start_time         char(8)                 null comment '预约开始时间（HH:mm:ss）',
    reservation_end_time           char(8)                 null comment '预约结束时间（HH:mm:ss）',
    reservation_interval_second    int                     null comment '预约间隔',
    reservation_count              int                     null comment '预约人数（每个时间段可预约的人数）',
    advance_reservation_days       int                     null comment '可提前预约天数',
    traveler_count                 int                     null comment '随行人数',
    reservation_notes              text                    null comment '预约须知（富文本）',
    sort                           int         default 0   null comment '排序',
    status                         char        default '0' null comment '状态（0正常/启用 1停用）',
    max_monthly_reservation_count  int                     null comment '每人每个月最多预约数量',
    max_monthly_cancellation_count int                     null comment '每月取消几次不能预约',
    reservation_frequency_days     int                     null comment '多少天内只能预约1次',
    create_by                      varchar(64) default ''  null comment '创建者',
    create_time                    datetime                null comment '创建时间',
    update_by                      varchar(64) default ''  null comment '更新者',
    update_time                    datetime                null comment '更新时间',
    remark                         varchar(500)            null comment '备注',
    del_flag                       char        default '0' null comment '删除标志（0代表存在 1代表删除）'
)
    comment '项目管理表';

create index idx_project_name
    on biz_spas_projects (project_name);

