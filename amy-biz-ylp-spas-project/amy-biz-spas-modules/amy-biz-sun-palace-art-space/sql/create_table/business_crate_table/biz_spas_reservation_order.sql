create table biz_spas_reservation_order
(
    reservation_order_id bigint auto_increment comment '预约订单ID'
        primary key,
    reservation_num      varchar(32)              not null comment '预约单号（根据预约时间生成，如 202609131210095112）',
    project_id           bigint                   not null comment '预约项目ID',
    reservation_user_id  bigint                   null comment '预约会员ID（关联 biz_spas_reservation_user.reservation_user_id，可空表示匿名预约）',
    name                 varchar(50)              not null comment '预约人姓名',
    phone                varchar(11)              not null comment '联系电话',
    id_type              tinyint                  not null comment '证件类型（1身份证 2护照 3港澳通行证 4台湾通行证 5军官证）',
    id_num               varchar(50)              not null comment '证件号码',
    guests_num           int                      null comment '预约人数（含预约人本人）',
    reservation_time     datetime                 null comment '预约时间',
    reservation_status   varchar(4)   default '0' null comment '状态（-1预约失败 0待核销 1已完成 2已过期 3已取消 4预约中）',
    status_msg           varchar(255)             null comment '预约状态说明（状态流转时写入的原因/补充说明，可为空）',
    verify_by            varchar(64)  default ''  null comment '核销人员',
    verify_time          datetime                 null comment '核销时间',
    cancel_time          datetime                 null comment '取消时间(状态变更为已取消时写入,用于按取消发生日统计)',
    comp_users           varchar(2000)            null comment '预约随行人身份信息（JSON 数组字符串，每个元素为 UserIdentity 字段序列化结果）',
    order_source         tinyint      default 1   not null comment '订单来源（1小程序预约 2后台手动添加）',
    create_by            varchar(64)  default ''  null comment '创建者',
    create_time          datetime                 null comment '创建时间',
    update_by            varchar(64)  default ''  null comment '更新者',
    update_time          datetime                 null comment '更新时间',
    remark               varchar(500) default ''  null comment '备注',
    del_flag             char         default '0' null comment '删除标志（0代表存在 1代表删除）',
    constraint uk_reservation_num
        unique (reservation_num)
)
    comment '预约订单表' charset = utf8mb4;

create index idx_order_del_project_time
    on biz_spas_reservation_order (del_flag, project_id, reservation_time);

create index idx_order_del_res_time
    on biz_spas_reservation_order (del_flag, reservation_time);

create index idx_order_del_status_verify
    on biz_spas_reservation_order (del_flag, reservation_status, verify_time);
