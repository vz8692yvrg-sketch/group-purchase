-- ============================================================
-- 修复：优惠券名称乱码
-- 现象：页面上券名显示为 æ»¡50å‡8å... 这类字符，说明 UTF-8 字节被按 latin1 解释
-- 原因：在服务器导入券数据时未指定字符集（mysql 客户端默认 latin1）
-- 用法：把本文件传到服务器后执行，UNHEX 写死字节，不受客户端字符集影响
--   mysql -uroot -p --default-character-set=utf8mb4 < fix_coupon_utf8.sql
-- ============================================================
SET NAMES utf8mb4;

-- 满50减8元券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E6BBA13530E5878F38E58583E588B8') USING utf8mb4)
 WHERE threshold = 50 AND amount = 8;

-- 满20减3元券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E6BBA13230E5878F33E58583E588B8') USING utf8mb4)
 WHERE threshold = 20 AND amount = 3;

-- 新人无门槛券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E696B0E4BABAE697A0E997A8E6A79BE588B8') USING utf8mb4)
 WHERE threshold = 0 AND amount = 2;

-- 校验：三行名字应为中文
SELECT id, name, threshold, amount, total, received, status
  FROM group_purchase.coupon ORDER BY id;
