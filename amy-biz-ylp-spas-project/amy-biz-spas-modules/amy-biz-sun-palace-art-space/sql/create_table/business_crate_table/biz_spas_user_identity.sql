create table biz_spas_user_identity
(
    user_identity_id    bigint auto_increment comment '记录ID'
        primary key,
    reservation_user_id bigint                   null comment '所属会员ID（关联 biz_spas_reservation_user.reservation_user_id，可空表示未绑定会员/随行人员）',
    name                varchar(50)              not null comment '用户姓名',
    id_type             int                      null comment '证件类型（1身份证 2护照 3港澳通行证 4台湾通行证 5军官证）',
    id_num              varchar(50)              not null comment '证件号码',
    gender              int                      null comment '性别（0女 1男）',
    phone               varchar(11)              not null comment '手机号码',
    is_follower         tinyint(1)   default 0   not null comment '是否跟随者（随行人）：0=否 1=是',
    create_by           varchar(64)  default ''  null comment '创建者',
    create_time         datetime                 null comment '创建时间',
    update_by           varchar(64)  default ''  null comment '更新者',
    update_time         datetime                 null comment '更新时间',
    remark              varchar(500) default ''  null comment '备注',
    del_flag            char         default '0' null comment '删除标志（0代表存在 1代表删除）'
)
    comment '用户身份信息表' charset = utf8mb4;


create index idx_phone
    on biz_spas_user_identity (phone);

create index idx_reservation_user_id
    on biz_spas_user_identity (reservation_user_id);
