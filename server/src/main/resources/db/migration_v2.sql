-- =====================================================================
-- v2 增量脚本：商品管理 + 公告
-- 适用于「已经初始化过数据库、不想重建」的环境，直接执行本文件即可。
-- 从零初始化请直接跑 schema.sql + data.sql（两份文件已包含同样内容）。
-- 执行：mysql -uroot -p123456 --default-character-set=utf8mb4 group_purchase -e "source D:/group-purchase/server/src/main/resources/db/migration_v2.sql"
-- =====================================================================

-- 1. 商品补两列：描述、计价单位（后台新增/编辑商品要用）
ALTER TABLE product
    ADD COLUMN description VARCHAR(255) DEFAULT NULL COMMENT '商品描述' AFTER category,
    ADD COLUMN unit        VARCHAR(8)   NOT NULL DEFAULT '份' COMMENT '计价单位' AFTER description;

-- 2. 公告表
CREATE TABLE IF NOT EXISTS notice (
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

-- 3. 修正商品分类：之前是随机循环塞的（小青菜被归到新鲜水果），按品名重新归类
UPDATE product SET category = CASE
    WHEN id IN (1, 10, 17, 26, 31, 39) THEN '时令蔬菜'
    WHEN id IN (2, 9, 18, 25, 32, 40)  THEN '新鲜水果'
    WHEN id IN (3, 11, 19, 27, 33)     THEN '肉禽蛋品'
    WHEN id IN (4, 12, 20, 28, 34)     THEN '水产海鲜'
    WHEN id IN (5, 13, 21, 29, 35)     THEN '乳品烘焙'
    WHEN id IN (6, 14, 22, 36)         THEN '粮油调味'
    WHEN id IN (7, 15, 23, 37)         THEN '冷冻速食'
    WHEN id IN (8, 16, 24, 30, 38)     THEN '日用百货'
    ELSE category END;

-- 4. 计价单位
UPDATE product SET unit = CASE
    WHEN id IN (1, 2, 9, 10, 11, 17, 18, 20, 25, 26, 27, 31, 32, 34, 39, 40) THEN '斤'
    WHEN id IN (3, 19, 23, 33, 35) THEN '盒'
    WHEN id IN (4, 5) THEN '箱'
    WHEN id IN (12, 13, 14, 22, 28, 29, 37) THEN '袋'
    WHEN id IN (6, 15, 7, 8) THEN '袋'
    WHEN id IN (21, 30) THEN '瓶'
    WHEN id IN (36) THEN '桶'
    WHEN id IN (24) THEN '提'
    WHEN id IN (38) THEN '卷'
    WHEN id IN (16) THEN '盒'
    ELSE unit END;

-- 5. 公告种子数据
INSERT INTO notice(title, content, top_flag, status) VALUES
('本周团购时间调整', '周一至周五 20:00 截单，次日下午 16:00 统一配送到各小区自提点，请留意团长通知。', 1, 1),
('冷链商品请当天取货', '水产、冷冻类商品到点后请当天取走；超过 48 小时未取的，团长会联系确认，避免变质。', 1, 1),
('一人一单规则说明', '同一场团购每位居民限购一次，取消未支付订单后会释放名额，可以重新参团。', 0, 1),
('限时限量规则说明', '每场团购限时开抢，倒计时结束前只要还有库存就能下单；付款后订单进入「拼团中」，满成团人数才算成团，成团后凭核销码到自提点取货。到点仍未成团的，已付金额原路退回；团长或管理员提前终止的场次同样全额退款。', 0, 1),
('新增自提点：社区活动中心', '自提点「社区活动中心」已开放，团长为李建国，附近居民下单时可选择该点自提。', 0, 1);
