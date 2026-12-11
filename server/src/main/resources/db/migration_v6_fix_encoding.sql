-- =====================================================================
-- v6 修复脚本：计价单位乱码 + 商品分类错位
--
-- 现象：后台商品列表「原价」列显示成  ¥86.66 / ä»½
-- 原因：当初在服务器上导入 schema 时 mysql 客户端是 latin1 连接，
--       于是 product.unit 的默认值 '份' 被存成了双重编码（ä»½），
--       而 data.sql 又没有显式写 unit，40 个商品全部落成了这个坏默认值。
--       同一个原因还导致 migration_v2 的第 3、4 步（分类 / 单位归位）没有生效，
--       商品分类还是 data.sql 里按 id 轮着塞的错值（火龙果被归到「时令蔬菜」）。
--
-- 用法（一定要带 --default-character-set=utf8mb4，否则本文件里的中文也会被写坏）：
--   mysql -uroot -p --default-character-set=utf8mb4 group_purchase < migration_v6_fix_encoding.sql
-- 重复执行安全（幂等）。
-- =====================================================================
SET NAMES utf8mb4;

-- ---------------------------------------------------------------
-- 1. 修正列默认值与注释（原来的 '份' 已经存坏，必须重写一次）
-- ---------------------------------------------------------------
ALTER TABLE product
    MODIFY COLUMN unit VARCHAR(8) NOT NULL DEFAULT '份' COMMENT '计价单位';

-- ---------------------------------------------------------------
-- 2. 把已双重编码的旧值还原成中文
--    原理：坏值本身是「UTF-8 字节被当成 latin1 解释」的结果，
--    所以先按 latin1 取回原始字节，再按 utf8mb4 重新解释。
--    只更新「还原后正好是 1~2 个汉字」的行，已经正常的行（如 斤、盒）不会被误改。
-- ---------------------------------------------------------------
UPDATE product
   SET unit = CONVERT(BINARY(CONVERT(unit USING latin1)) USING utf8mb4)
 WHERE CONVERT(BINARY(CONVERT(unit USING latin1)) USING utf8mb4) REGEXP '^[\\p{Han}]{1,2}$';

-- ---------------------------------------------------------------
-- 3. 商品分类按 id 归位（与 migration_v2 第 3 步一致）
--    只动种子数据行（description 为空）——后台手工编辑过的商品不覆盖
-- ---------------------------------------------------------------
UPDATE product SET category = CASE
    WHEN id IN (1, 10, 17, 26, 31, 39) THEN '时令蔬菜'
    WHEN id IN (2, 9, 18, 25, 32, 40)  THEN '新鲜水果'
    WHEN id IN (3, 11, 19, 27, 33)     THEN '肉禽蛋品'
    WHEN id IN (4, 12, 20, 28, 34)     THEN '水产海鲜'
    WHEN id IN (5, 13, 21, 29, 35)     THEN '乳品烘焙'
    WHEN id IN (6, 14, 22, 36)         THEN '粮油调味'
    WHEN id IN (7, 15, 23, 37)         THEN '冷冻速食'
    WHEN id IN (8, 16, 24, 30, 38)     THEN '日用百货'
    ELSE category END
 WHERE description IS NULL;

-- ---------------------------------------------------------------
-- 4. 计价单位按 id 归位（与 migration_v2 第 4 步一致）
-- ---------------------------------------------------------------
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
    ELSE unit END
 WHERE description IS NULL;

-- ---------------------------------------------------------------
-- 5. 校验：unit 不应再出现 ä / å / æ 这类字符，分类应与品名匹配
-- ---------------------------------------------------------------
SELECT id, name, category, unit, origin_price FROM product ORDER BY id;
