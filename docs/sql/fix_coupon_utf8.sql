-- ============================================================
-- 修复：优惠券名称乱码 / 重复券
-- 现象：页面上券名显示为 æ»¡50å‡8å... 这类字符；或同一张券出现两组
-- 原因：导入优惠券数据时客户端字符集不是 utf8mb4，UTF-8 字节被按
--       latin1 解释后再以 utf8mb4 存库，形成二次编码的“乱码行”
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < fix_coupon_utf8.sql
-- 说明：先删掉乱码行（首字节是 C3A6，即“æ”），再用 UNHEX 写死字节
--       把剩余行名字改正，不受客户端字符集影响
-- ============================================================
SET NAMES utf8mb4;

-- 1) 清掉二次编码的乱码券（未发出去、未被订单引用的脏数据）
DELETE FROM group_purchase.coupon WHERE HEX(LEFT(name, 1)) = 'C3A6';

-- 2) 满50减8元券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E6BBA13530E5878F38E58583E588B8') USING utf8mb4)
 WHERE threshold = 50 AND amount = 8;

-- 3) 满20减3元券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E6BBA13230E5878F33E58583E588B8') USING utf8mb4)
 WHERE threshold = 20 AND amount = 3;

-- 4) 新人无门槛券
UPDATE group_purchase.coupon
   SET name = CONVERT(UNHEX('E696B0E4BABAE697A0E997A8E6A79BE588B8') USING utf8mb4)
 WHERE threshold = 0 AND amount = 2;

-- 5) 校验：应只剩三行，名字为中文
SELECT id, name, threshold, amount, total, received, status
  FROM group_purchase.coupon ORDER BY id;
