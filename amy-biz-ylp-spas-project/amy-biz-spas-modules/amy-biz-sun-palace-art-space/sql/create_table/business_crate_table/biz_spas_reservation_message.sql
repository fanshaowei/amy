
create table biz_spas_reservation_message
(
    reservation_message_id bigint auto_increment comment '预约消息ID'
        primary key,
    msg_content            longtext                 null comment '消息内容（MQ 发送载荷，通常为 JSON 字符串）',
    status                 int          default 1   not null comment '预约消息状态（0失败 1待发送 2已发送 3成功，见 ReservationMessageStatus）',
    retry_count            int          default 0   not null comment '重试次数',
    create_by              varchar(64)  default ''  null comment '创建者',
    create_time            datetime                 null comment '创建时间',
    update_by              varchar(64)  default ''  null comment '更新者',
    update_time            datetime                 null comment '更新时间',
    remark                 varchar(500) default ''  null comment '备注',
    del_flag               char         default '0' null comment '删除标志（0代表存在 1代表删除）'
)
    comment '预约消息发送记录表（outbox）' charset = utf8mb4;

create index idx_status
    on biz_spas_reservation_message (status);



