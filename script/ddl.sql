-- 弹幕消息原始数据表
create table tt.mms_bullet_message
(
    id          varchar(128) null comment '消息ID',
    room_id     bigint       null comment '房间ID',
    member_id   bigint       null comment '用户ID',
    content     varchar(512) null comment '弹幕内容',
    message_at  int          null comment '消息发送时刻(秒级)',
    create_time timestamp    null comment '创建时间'
) comment '弹幕消息表' collate = utf8mb4_unicode_ci;

-- 弹幕消息聚合展示表
create table tt.mms_bullet_message_show
(
    room_id      bigint not null comment '房间ID',
    message_at   int    not null comment '消息发送时刻(分钟级)',
    message_list json   not null comment '聚合后的弹幕消息列表',
    primary key (room_id, message_at)
) comment '弹幕消息聚合展示表' collate = utf8mb4_unicode_ci;

-- 动态内容表
create table tt.pms_post
(
    id         bigint unsigned auto_increment comment '动态ID'
        primary key,
    member_id  bigint unsigned                     not null comment '用户ID',
    content    text                                null comment '动态文本内容',
    created_at timestamp default CURRENT_TIMESTAMP not null comment '创建时间'
) comment '动态内容表' collate = utf8mb4_unicode_ci;

create index idx_user_id_created_at
    on tt.pms_post (member_id asc, created_at desc);

-- 动态计数器备份表
create table tt.pms_post_counter
(
    id             bigint unsigned                           not null comment '动态ID'
        primary key,
    view_count     bigint unsigned default '0'               not null comment '查看数',
    like_count     bigint unsigned default '0'               not null comment '点赞数',
    comment_count  bigint unsigned default '0'               not null comment '评论数',
    forward_count  bigint unsigned default '0'               not null comment '转发数',
    last_synced_at timestamp       default CURRENT_TIMESTAMP not null on update CURRENT_TIMESTAMP comment '最后同步时间'
) comment '动态计数器备份表' collate = utf8mb4_unicode_ci;

-- 动态点赞表
create table tt.pms_post_like
(
    id         bigint unsigned auto_increment comment '主键'
        primary key,
    member_id  bigint unsigned                     not null comment '用户ID',
    post_id    bigint unsigned                     null comment '帖子ID',
    created_at timestamp default CURRENT_TIMESTAMP not null comment '创建时间'
) comment '动态点赞表' collate = utf8mb4_unicode_ci;

create index idx_member_id_created_at
    on tt.pms_post_like (member_id asc, created_at desc);

-- 关注者关系表
create table tt.ums_followed
(
    id          varchar(128)                       not null comment '关系ID'
        primary key,
    state       smallint                           not null comment '关系状态',
    update_time datetime default CURRENT_TIMESTAMP null comment '更新时间'
) comment '关注者关系表' collate = utf8mb4_unicode_ci;

-- 关注中关系表
create table tt.ums_following
(
    id          varchar(128)                       not null comment '关系ID'
        primary key,
    state       smallint                           not null comment '关系状态',
    update_time datetime default CURRENT_TIMESTAMP null comment '更新时间'
) comment '关注中关系表' collate = utf8mb4_unicode_ci;

create table tt.ums_member
(
    id          bigint auto_increment
        primary key,
    username    varchar(64) null comment '用户名',
    password    varchar(64) null comment '密码',
    status      int         null comment '帐号启用状态:0->禁用；1->启用',
    create_time datetime    null comment '注册时间',
    phone       varchar(64) null comment '手机号',
    constraint idx_username
        unique (username)
) comment '会员表' charset = utf8mb3
                   row_format = DYNAMIC;

create table tt.ums_member_role_relation
(
    id        bigint auto_increment
        primary key,
    member_id bigint null comment '用户ID',
    role_id   bigint null comment '角色ID'
) comment '后台用户角色关系表' charset = utf8mb3
                               row_format = DYNAMIC;

create table tt.ums_permission
(
    id    bigint auto_increment
        primary key,
    name  varchar(100) null comment '名称',
    value varchar(200) null comment '权限值',
    uri   varchar(200) null comment '前端资源路径'
) comment '后台用户权限表' charset = utf8mb3
                           row_format = DYNAMIC;

create table tt.ums_role
(
    id    bigint auto_increment
        primary key,
    name  varchar(100) null comment '名称',
    value varchar(500) null comment '描述'
) comment '后台用户角色表' charset = utf8mb3
                           row_format = DYNAMIC;

create table tt.ums_role_permission_relation
(
    id            bigint auto_increment
        primary key,
    role_id       bigint null,
    permission_id bigint null
) comment '后台用户角色和权限关系表' charset = utf8mb3
                                     row_format = DYNAMIC;

create table tt.vms_video
(
    id          bigint auto_increment comment '主键id'
        primary key,
    member_id   bigint        null comment '所属用户',
    file_id     varchar(255)  null comment '物理文件id',
    md5         varchar(1024) null comment 'md5',
    state       int           null comment '状态：0=上传中，1=处理完成',
    create_time datetime      null comment '日期'
);

create table tt.vms_video_chunk
(
    id       bigint auto_increment comment '视频版本id'
        primary key,
    file_id  varchar(255)  null comment '所属物理文件id',
    chunk_no int           null comment '分段id',
    url      varchar(1024) null comment '对象存储地址',
    status   int           null comment '状态：00=未上传，01=正在上传，11=正在编码，10=处理完成'
);

create table tt.vms_video_resolution
(
    id           bigint auto_increment comment '主键'
        primary key,
    file_id      varchar(255)  null comment '所属物理文件',
    chunk_no     int           null comment '分片id',
    resolution   varchar(255)  null comment '分辨率',
    video_url    varchar(1024) null comment '视频url',
    cover_url    varchar(1024) null comment '封面url',
    subtitle_url varchar(1024) null comment '字幕url'
);

CREATE TABLE `tt.lms_leaderboard_config`
(
    `id`                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `rank_id`            VARCHAR(64)     NOT NULL COMMENT '榜单业务唯一标识',
    `rank_name`          VARCHAR(128)    NOT NULL COMMENT '榜单可读名称',
    `status`             TINYINT(1)      NOT NULL DEFAULT '0' COMMENT '榜单状态, 1:启用, 0:禁用',
    `trigger_events`     JSON            NOT NULL COMMENT '触发榜单更新的事件类型列表',
    `target_entity_type` VARCHAR(32)     NOT NULL COMMENT '榜单统计主体类型',
    `dimension_keys`     JSON            NOT NULL COMMENT '构成子榜单的维度键列表',
    `time_granularities` JSON            NOT NULL COMMENT '时间粒度列表',
    `create_time`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_rank_id` (`rank_id`) COMMENT '榜单ID全局唯一'
);
CREATE TABLE `tt.lms_leaderboard_data`
(
    `rank_id`      VARCHAR(64)      NOT NULL COMMENT '榜单业务唯一标识，leaderboard_config.rank_id',
    `sub_rank_key` VARCHAR(255)     NOT NULL COMMENT '子榜单唯一键, 由维度和时间拼接而成',
    `entity_id`    BIGINT UNSIGNED  NOT NULL COMMENT '上榜实体ID',
    `score`        DOUBLE PRECISION NOT NULL DEFAULT '0' COMMENT '当前总积分',
    `rank`         INT UNSIGNED     NOT NULL DEFAULT '0' COMMENT '排名快照',
    `update_time`  DATETIME         NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`rank_id`, `sub_rank_key`, `entity_id`),
    KEY `idx_rank_score` (`rank_id`, `sub_rank_key`, `score` DESC) COMMENT '用于快速查询特定子榜单的排序'
);

CREATE TABLE `tt.lms_leaderboard_rule`
(
    `id`                 BIGINT UNSIGNED                         NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `rank_id`            VARCHAR(64)                             NOT NULL COMMENT '关联的榜单业务ID, leaderboard_config.rank_id',
    `rule_name`          VARCHAR(128)                            NOT NULL COMMENT '规则可读名称',
    `event_type`         VARCHAR(64)                             NOT NULL COMMENT '规则对应的事件类型',
    `status`             TINYINT(1)                              NOT NULL DEFAULT '0' COMMENT '规则状态, 1:启用, 0:禁用',
    `calculation_mode`   ENUM ('FIXED', 'PAYLOAD', 'MULTIPLIER') NOT NULL COMMENT '积分计算模式',
    `calculation_params` JSON                                    NOT NULL COMMENT '积分计算参数, 取决于calculation_mode',
    `create_time`        DATETIME                                NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`        DATETIME                                NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_rank_event` (`rank_id`, `event_type`, `status` DESC) COMMENT '用于快速查找榜单的有效积分规则'
);