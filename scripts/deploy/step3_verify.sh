#!/bin/bash
set -e
BASE=http://127.0.0.1

tok() {
  curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
    -d "{\"username\":\"$1\",\"password\":\"123456\"}" \
    | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p'
}

T=$(tok user03)
echo "token len: ${#T}"

echo "--- 1) 个人资料接口 ---"
curl -s -H "Authorization: Bearer $T" $BASE/api/users/profile
echo
echo "--- 2) 优惠券接口（券名是否为中文）---"
curl -s -H "Authorization: Bearer $T" $BASE/api/coupons | head -c 400
echo
echo "--- 3) 活动列表是否带 coverImg ---"
curl -s "$BASE/api/activities?page=1&size=2" | head -c 400
echo
echo "--- 4) 上传图片 ---"
UP=$(curl -s -F "file=@/opt/gp/app/web/dist/img/1.jpg" -H "Authorization: Bearer $T" $BASE/api/files/upload)
echo "$UP"
URL=$(echo "$UP" | sed -n 's/.*"data":"\([^"]*\)".*/\1/p')
echo "--- 5) 静态访问 $URL ---"
curl -s -o /dev/null -w 'status=%{http_code} type=%{content_type} size=%{size_download}\n' "$BASE$URL"
echo "--- 6) 前端资源版本 ---"
curl -s $BASE/ | grep -o 'assets/index-[^"]*'
