-- =====================================================================
-- v3 增量脚本：优惠券 + 售后（申请退款审核） + 团长佣金
-- 适用于「已经初始化过数据库、不想重建」的环境，直接执行本文件即可。
-- 从零初始化请跑 schema.sql + data.sql（两份文件已包含同样内容）。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 group_purchase < migration_v3.sql
-- =====================================================================

-- 1. 订单补两列：优惠券抵扣金额、使用的用户券
ALTER TABLE group_order
    ADD COLUMN discount_amount DECIMAL(10, 2) NOT NULL DEFAULT 0 COMMENT '优惠券抵扣金额' AFTER amount,
    ADD COLUMN user_coupon_id BIGINT DEFAULT NULL COMMENT '使用的用户券 ID' AFTER discount_amount;

-- 2. 自提点补佣金比例（团长按订单实付金额计提）
ALTER TABLE pickup_point
    ADD COLUMN commission_rate DECIMAL(5, 4) NOT NULL DEFAULT 0.0500 COMMENT '团长佣金比例' AFTER status;

UPDATE pickup_point SET commission_rate = 0.0500 WHERE commission_rate IS NULL;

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
