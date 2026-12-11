#!/bin/bash
set -e
cd /opt/gp

MYSQL="docker exec -i gp-mysql mysql -uroot -p123456 --default-character-set=utf8mb4"

echo "--- 1) 执行 migration_v4（加 avatar / cover_img）---"
$MYSQL < app_new/server/src/main/resources/db/migration_v4.sql 2>/dev/null || true

echo "--- 2) 校验列是否存在 ---"
docker exec gp-mysql mysql -uroot -p123456 -N -e "
SELECT CONCAT('sys_user.avatar=', COUNT(*)) FROM information_schema.columns
 WHERE table_schema='group_purchase' AND table_name='sys_user' AND column_name='avatar';
SELECT CONCAT('group_activity.cover_img=', COUNT(*)) FROM information_schema.columns
 WHERE table_schema='group_purchase' AND table_name='group_activity' AND column_name='cover_img';
" 2>/dev/null

echo "--- 3) 修优惠券乱码 ---"
$MYSQL < app_new/docs/sql/fix_coupon_utf8.sql 2>/dev/null

echo "--- 4) 券名确认 ---"
docker exec gp-mysql mysql -uroot -p123456 -N -e "
SELECT id, name, threshold, amount FROM group_purchase.coupon ORDER BY id;
" 2>/dev/null
