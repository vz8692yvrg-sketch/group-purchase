#!/bin/bash
BASE=http://127.0.0.1
FILE=$(ls /opt/gp/app/docs/screens/*.png | head -1)
echo "upload file: $FILE"

T=$(curl -s -X POST $BASE/api/auth/login -H 'Content-Type: application/json' \
      -d '{"username":"user03","password":"123456"}' \
      | sed -n 's/.*"accessToken":"\([^"]*\)".*/\1/p')
echo "token len: ${#T}"

echo "--- upload ---"
UP=$(curl -s -F "file=@$FILE" -H "Authorization: Bearer $T" $BASE/api/files/upload)
echo "$UP"

URL=$(echo "$UP" | sed -n 's/.*"data":"\([^"]*\)".*/\1/p')
if [ -n "$URL" ]; then
  echo "--- static GET $URL ---"
  curl -s -o /dev/null -w 'status=%{http_code} type=%{content_type} size=%{size_download}\n' "$BASE$URL"
  echo "--- 落盘位置 ---"
  ls -l /var/lib/docker/volumes/group-purchase_gp-uploads/_data 2>/dev/null | tail -3 || echo '(卷内不可见，略)'
  docker exec gp-server ls -l /app/uploads | tail -3
else
  echo '!!! 上传未返回 url，打印一次带状态码的请求'
  curl -s -w '\nhttp=%{http_code}\n' -F "file=@$FILE" -H "Authorization: Bearer $T" $BASE/api/files/upload
fi
