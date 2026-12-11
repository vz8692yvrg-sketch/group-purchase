-- ============================================================
-- migration_v4：个人中心与活动封面
-- 1) sys_user 增加头像字段，个人中心可上传/更换
-- 2) group_activity 增加封面字段，团长开团时可上传自定义封面
--    为空时前端回落到 product.cover_img，历史活动不受影响
-- 仅需执行一次（MySQL 8 不支持 ADD COLUMN IF NOT EXISTS）
-- ============================================================
SET NAMES utf8mb4;

USE group_purchase;

ALTER TABLE sys_user
    ADD COLUMN avatar VARCHAR(255) DEFAULT NULL COMMENT '头像地址' AFTER real_name;

ALTER TABLE group_activity
    ADD COLUMN cover_img VARCHAR(255) DEFAULT NULL COMMENT '活动封面（团长上传，为空时取商品封面）' AFTER product_id;
