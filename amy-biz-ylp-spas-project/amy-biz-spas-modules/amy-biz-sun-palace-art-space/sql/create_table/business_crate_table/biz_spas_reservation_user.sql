create table biz_spas_reservation_user
(
    reservation_user_id bigint auto_increment comment '会员ID'
        primary key,
    nickname            varchar(255) default ''  null comment '微信昵称',
    name                varchar(50)  default ''  null comment '真实姓名',
    phone               varchar(11)  default ''  null comment '手机号',
    avatar_img_url      varchar(255)             null comment '微信头像地址',
    open_id             varchar(100) default ''  null comment '微信 openid',
    id_num              varchar(18)  default ''  null comment '身份证号码',
    token               varchar(500) default ''  null comment '微信接口 token',
    status              varchar(2)   default '1' null comment '状态（0停用 1正常 -1删除）',
    type                tinyint(1)   default 1   null comment '类型（1用户 2核销员）',
    is_verified         tinyint(1)   default 0   null comment '是否实名认证（0否 1是）',
    create_by           varchar(64)  default ''  null comment '创建者',
    create_time         datetime                 null comment '创建时间',
    update_by           varchar(64)  default ''  null comment '更新者',
    update_time         datetime                 null comment '更新时间',
    remark              varchar(500) default ''  null comment '备注',
    del_flag            char         default '0' null comment '删除标志（0代表存在 1代表删除）',
    constraint uk_open_id
        unique (open_id)
)
    comment '预约会员表' charset = utf8mb4;

create index idx_phone
    on biz_spas_reservation_user (phone);
