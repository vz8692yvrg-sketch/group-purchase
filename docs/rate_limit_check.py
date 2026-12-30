# -*- coding: utf-8 -*-
"""限流验证：同一用户 1 秒内连发 15 次下单请求，验证 Redis + Lua 滑动窗口（5 次/秒）"""
import time
import requests

BASE = "http://localhost:8080"
USER = "stress0001"
PWD = "123456"
ACT_ID = 100
N = 15

s = requests.Session()
r = s.post(BASE + "/api/auth/login", json={"username": USER, "password": PWD}, timeout=15).json()
token = r["data"]["accessToken"]
hdr = {"Authorization": "Bearer " + token}
print("账号：%s（居民），目标接口：POST /api/orders，限流规则：同一用户 1 秒内最多 5 次" % USER)
print("-" * 78)

codes = []
t0 = time.time()
for i in range(1, N + 1):
    ts = time.strftime("%H:%M:%S") + (".%03d" % (int(time.time() * 1000) % 1000))
    resp = s.post(BASE + "/api/orders", json={"activityId": ACT_ID, "quantity": 1}, headers=hdr, timeout=15)
    body = resp.json()
    codes.append(resp.status_code)
    print("#%02d  %s  HTTP %s  code=%s  %s" % (i, ts, resp.status_code, body.get("code"), body.get("message")))
elapsed = time.time() - t0
print("-" * 78)
print("共 %d 次请求，耗时 %.2fs；HTTP 200：%d 次，HTTP 429：%d 次；触发限流后返回 code=42901"
      % (N, elapsed, codes.count(200), codes.count(429)))
