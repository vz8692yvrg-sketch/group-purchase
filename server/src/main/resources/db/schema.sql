-- =====================================================================
-- 社区团购（生鲜自提）拼团系统  建表脚本
-- MySQL 8.0 / utf8mb4 / InnoDB
-- 执行方式：mysql -uroot -p < schema.sql
-- =====================================================================
DROP DATABASE IF EXISTS group_purchase;
CREATE DATABASE group_purchase DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE group_purchase;

-- 1. 用户
CREATE TABLE sys_user (
    id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    username   VARCHAR(32)  NOT NULL COMMENT '登录名，唯一',
    password   CHAR(60)     NOT NULL COMMENT 'BCrypt 密文',
    phone      VARCHAR(20)           DEFAULT NULL COMMENT '手机号，唯一',
    real_name  VARCHAR(32)           DEFAULT NULL COMMENT '真实姓名',
    avatar     VARCHAR(255)          DEFAULT NULL COMMENT '头像地址',
    status     TINYINT      NOT NULL DEFAULT 1 COMMENT '1 正常 0 禁用',
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_username (username),
    UNIQUE KEY uk_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户表';

-- 2. 角色
CREATE TABLE sys_role (
    id        BIGINT      NOT NULL AUTO_INCREMENT COMMENT '主键',
    role_code VARCHAR(20) NOT NULL COMMENT 'RESIDENT/LEADER/ADMIN',
    role_name VARCHAR(20) NOT NULL COMMENT '角色名称',
    PRIMARY KEY (id),
    UNIQUE KEY uk_role_code (role_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '角色表';

-- 3. 用户角色
CREATE TABLE sys_user_role (
    id      BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    role_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (user_id, role_id),
    KEY idx_role_id (role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户角色关联表';

-- 4. 自提点（与团长一对一）
CREATE TABLE pickup_point (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    name           VARCHAR(64) NOT NULL COMMENT '自提点名称',
    address        VARCHAR(255) NOT NULL COMMENT '详细地址',
    leader_user_id BIGINT               DEFAULT NULL COMMENT '团长用户 ID，唯一',
    status         TINYINT     NOT NULL DEFAULT 1 COMMENT '1 营业 0 停用',
    commission_rate DECIMAL(5, 4) NOT NULL DEFAULT 0.0500 COMMENT '团长佣金比例',
    PRIMARY KEY (id),
    UNIQUE KEY uk_leader_user (leader_user_id),
    CONSTRAINT fk_pp_leader FOREIGN KEY (leader_user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '自提点表';

-- 5. 商品
CREATE TABLE product (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    name         VARCHAR(64)   NOT NULL COMMENT '商品名称',
    cover_img    VARCHAR(255)           DEFAULT NULL COMMENT '封面图',
    origin_price DECIMAL(10, 2) NOT NULL COMMENT '原价',
    category     VARCHAR(32)   NOT NULL COMMENT '分类',
    description  VARCHAR(255)           DEFAULT NULL COMMENT '商品描述',
    unit         VARCHAR(8)    NOT NULL DEFAULT '份' COMMENT '计价单位',
    status       TINYINT       NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    PRIMARY KEY (id),
    KEY idx_category (category)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '商品表';

-- 6. 团购活动
CREATE TABLE group_activity (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    product_id      BIGINT        NOT NULL,
    cover_img       VARCHAR(255)           DEFAULT NULL COMMENT '活动封面（为空取商品封面）',
    pickup_point_id BIGINT        NOT NULL,
    group_price     DECIMAL(10, 2) NOT NULL COMMENT '团购价',
    target_count    INT           NOT NULL COMMENT '成团人数',
    limit_per_user  INT           NOT NULL DEFAULT 1 COMMENT '每人限购',
    start_time      DATETIME      NOT NULL,
    end_time        DATETIME      NOT NULL,
    stock           INT           NOT NULL COMMENT '总库存',
    sold            INT           NOT NULL DEFAULT 0 COMMENT '已售/已占用',
    status          TINYINT       NOT NULL DEFAULT 0 COMMENT '0待开始 1进行中 2已结束 3已终止',
    grouped         TINYINT       NOT NULL DEFAULT 0 COMMENT '1 已成团（已付款人数达到成团目标）',
    version         INT           NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',
    created_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_status_end (status, end_time),
    KEY idx_product (product_id),
    CONSTRAINT fk_ga_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_ga_point FOREIGN KEY (pickup_point_id) REFERENCES pickup_point (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '团购活动表';

-- 7. 团购订单
CREATE TABLE group_order (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    activity_id BIGINT        NOT NULL,
    user_id     BIGINT        NOT NULL,
    quantity        INT           NOT NULL DEFAULT 1,
    amount          DECIMAL(10, 2) NOT NULL,
    discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0 COMMENT '优惠券抵扣金额',
    user_coupon_id  BIGINT                 DEFAULT NULL COMMENT '使用的用户券 ID',
    active_flag BIGINT                 DEFAULT NULL COMMENT '有效订单=user_id，取消后置 NULL，配合唯一索引实现一人一单',
    status      TINYINT       NOT NULL DEFAULT 0 COMMENT '0待支付 1已支付 2待提货 3已提货 4已取消 5已退款',
    verify_code VARCHAR(32)            DEFAULT NULL COMMENT '一次性核销码',
    pay_time    DATETIME               DEFAULT NULL,
    verify_time DATETIME               DEFAULT NULL,
    version     INT           NOT NULL DEFAULT 0,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_activity_user (activity_id, user_id, active_flag),
    UNIQUE KEY uk_verify_code (verify_code),
    KEY idx_user (user_id),
    KEY idx_activity_status (activity_id, status),
    CONSTRAINT fk_go_activity FOREIGN KEY (activity_id) REFERENCES group_activity (id),
    CONSTRAINT fk_go_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '团购订单表';

-- 8. 支付流水
CREATE TABLE payment_record (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    order_id      BIGINT        NOT NULL,
    out_trade_no  VARCHAR(64)   NOT NULL COMMENT '外部交易号，唯一，回调幂等的物理保障',
    amount        DECIMAL(10, 2) NOT NULL,
    pay_status    TINYINT       NOT NULL DEFAULT 1 COMMENT '1 成功 2 已退款',
    callback_time DATETIME               DEFAULT NULL,
    created_at    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_out_trade_no (out_trade_no),
    KEY idx_order (order_id),
    CONSTRAINT fk_pr_order FOREIGN KEY (order_id) REFERENCES group_order (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '支付流水表';

-- 9. 核销记录
CREATE TABLE verify_record (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    order_id       BIGINT      NOT NULL COMMENT '唯一，保证重复核销失败',
    leader_user_id BIGINT      NOT NULL,
    verify_time    DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    client_ip      VARCHAR(64)          DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_order (order_id),
    CONSTRAINT fk_vr_order FOREIGN KEY (order_id) REFERENCES group_order (id),
    CONSTRAINT fk_vr_leader FOREIGN KEY (leader_user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '核销记录表';

-- 10. 退款记录
CREATE TABLE refund_record (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    order_id    BIGINT        NOT NULL,
    activity_id BIGINT        NOT NULL,
    amount      DECIMAL(10, 2) NOT NULL,
    status      TINYINT       NOT NULL DEFAULT 1 COMMENT '1 已退款 0 退款失败',
    reason      VARCHAR(128)           DEFAULT NULL,
    created_at  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_refund_activity (activity_id),
    KEY idx_refund_status (status),
    CONSTRAINT fk_rr_order FOREIGN KEY (order_id) REFERENCES group_order (id),
    CONSTRAINT fk_rr_activity FOREIGN KEY (activity_id) REFERENCES group_activity (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '退款记录表';

-- 11. 库存流水
CREATE TABLE stock_log (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    activity_id  BIGINT      NOT NULL,
    order_id     BIGINT               DEFAULT NULL,
    source       VARCHAR(16) NOT NULL COMMENT 'REDIS 预扣 / DB 落账 / ROLLBACK 回补',
    before_stock INT         NOT NULL,
    after_stock  INT         NOT NULL,
    created_at   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_stock_activity (activity_id),
    CONSTRAINT fk_sl_activity FOREIGN KEY (activity_id) REFERENCES group_activity (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '库存流水表';

-- 12. 公告（平台运营在后台发布，首页与活动列表展示）
CREATE TABLE notice (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    title      VARCHAR(100)  NOT NULL COMMENT '标题',
    content    VARCHAR(1000) NOT NULL COMMENT '正文',
    top_flag   TINYINT       NOT NULL DEFAULT 0 COMMENT '1 置顶 0 普通',
    status     TINYINT       NOT NULL DEFAULT 1 COMMENT '1 发布 0 下线',
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_notice_list (status, top_flag, id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '公告表';

-- 3. 优惠券模板
CREATE TABLE IF NOT EXISTS coupon (
    id         BIGINT        NOT NULL AUTO_INCREMENT,
    name       VARCHAR(64)   NOT NULL COMMENT '券名称',
    threshold  DECIMAL(10, 2) NOT NULL DEFAULT 0 COMMENT '使用门槛，0 表示无门槛',
    amount     DECIMAL(10, 2) NOT NULL COMMENT '抵扣面额',
    total      INT           NOT NULL COMMENT '发行总量',
    received   INT           NOT NULL DEFAULT 0 COMMENT '已领取数量',
    start_time DATETIME      NOT NULL COMMENT '可领取开始时间',
    end_time   DATETIME      NOT NULL COMMENT '可领取/可使用截止时间',
    status     TINYINT       NOT NULL DEFAULT 1 COMMENT '1 上架 0 下架',
    created_at DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_name (name),
    KEY idx_coupon_status (status, end_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '优惠券模板表';

-- 4. 用户领取的券
CREATE TABLE IF NOT EXISTS user_coupon (
    id          BIGINT   NOT NULL AUTO_INCREMENT,
    coupon_id   BIGINT   NOT NULL,
    user_id     BIGINT   NOT NULL,
    status      TINYINT  NOT NULL DEFAULT 0 COMMENT '0 未使用 1 已使用 2 已过期',
    order_id    BIGINT            DEFAULT NULL COMMENT '使用的订单',
    received_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at     DATETIME          DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_user (coupon_id, user_id),
    KEY idx_user_status (user_id, status),
    CONSTRAINT fk_uc_coupon FOREIGN KEY (coupon_id) REFERENCES coupon (id),
    CONSTRAINT fk_uc_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '用户优惠券表';

-- 5. 售后申请（居民申请 → 管理员审核）
CREATE TABLE IF NOT EXISTS refund_apply (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    order_id     BIGINT        NOT NULL,
    user_id      BIGINT        NOT NULL,
    activity_id  BIGINT        NOT NULL,
    amount       DECIMAL(10, 2) NOT NULL COMMENT '申请退款金额（实付）',
    reason       VARCHAR(200)  NOT NULL COMMENT '申请原因',
    status       TINYINT       NOT NULL DEFAULT 0 COMMENT '0 待审核 1 已通过 2 已驳回',
    audit_by     BIGINT                 DEFAULT NULL,
    audit_time   DATETIME               DEFAULT NULL,
    audit_remark VARCHAR(200)           DEFAULT NULL,
    created_at   DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refund_order (order_id),
    KEY idx_refund_apply_status (status),
    KEY idx_refund_apply_user (user_id),
    CONSTRAINT fk_ra_order FOREIGN KEY (order_id) REFERENCES group_order (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '售后退款申请表';

-- 6. 团长佣金（成团时生成，核销后结算，退款作废）
CREATE TABLE IF NOT EXISTS commission (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    order_id       BIGINT        NOT NULL,
    activity_id    BIGINT        NOT NULL,
    leader_user_id BIGINT        NOT NULL,
    order_amount   DECIMAL(10, 2) NOT NULL COMMENT '订单实付金额',
    rate           DECIMAL(5, 4) NOT NULL COMMENT '计提比例',
    amount         DECIMAL(10, 2) NOT NULL COMMENT '佣金金额',
    status         TINYINT       NOT NULL DEFAULT 0 COMMENT '0 待结算 1 已结算 2 已作废',
    created_at     DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    settled_at     DATETIME               DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_commission_order (order_id),
    KEY idx_commission_leader (leader_user_id, status),
    CONSTRAINT fk_cm_order FOREIGN KEY (order_id) REFERENCES group_order (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '团长佣金表';

-- 7. 种子券：新手无门槛、满 20 减 3、满 50 减 8
INSERT IGNORE INTO coupon(name, threshold, amount, total, received, start_time, end_time, status) VALUES
('新人无门槛券', 0.00, 2.00, 200, 0, DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_ADD(NOW(), INTERVAL 180 DAY), 1),
('满20减3元券', 20.00, 3.00, 300, 0, DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_ADD(NOW(), INTERVAL 90 DAY), 1),
('满50减8元券', 50.00, 8.00, 200, 0, DATE_SUB(NOW(), INTERVAL 30 DAY), DATE_ADD(NOW(), INTERVAL 90 DAY), 1);

