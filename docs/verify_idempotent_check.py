# -*- coding: utf-8 -*-
"""核销幂等验证：同一核销码连续核销 5 次，仅第 1 次成功"""
import subprocess
import time
import requests

BASE = "http://localhost:8080"
LEADER = "leader01"
PWD = "123456"
ORDER_ID = 347
VERIFY_CODE = "V1000347"
MYSQL = r"D:\app\app2\Server\bin\mysql.exe"

s = requests.Session()
token = s.post(BASE + "/api/auth/login", json={"username": LEADER, "password": PWD}, timeout=15).json()["data"]["accessToken"]
hdr = {"Authorization": "Bearer " + token}
print("账号：%s（团长，桂花苑自提点），订单 id=%d，核销码：%s" % (LEADER, ORDER_ID, VERIFY_CODE))
print("-" * 78)

ok = 0
for i in range(1, 6):
    ts = time.strftime("%H:%M:%S") + (".%03d" % (int(time.time() * 1000) % 1000))
    resp = s.post(BASE + "/api/orders/%d/verify" % ORDER_ID, json={"verifyCode": VERIFY_CODE}, headers=hdr, timeout=15)
    body = resp.json()
    if body.get("code") == 0:
        ok += 1
    print("#%d  %s  HTTP %s  code=%s  %s" % (i, ts, resp.status_code, body.get("code"), body.get("message")))

cnt = subprocess.run([MYSQL, "-uroot", "-p123456", "-D", "group_purchase", "-N", "-e",
                      "SELECT COUNT(*) FROM verify_record WHERE order_id=%d" % ORDER_ID],
                     capture_output=True, text=True).stdout.strip()
status = subprocess.run([MYSQL, "-uroot", "-p123456", "-D", "group_purchase", "-N", "-e",
                         "SELECT status FROM group_order WHERE id=%d" % ORDER_ID],
                        capture_output=True, text=True).stdout.strip()
print("-" * 78)
print("连续核销 5 次：成功 %d 次，失败 %d 次；数据库 verify_record 记录数=%s，订单最终状态=%s（3=已核销）"
      % (ok, 5 - ok, cnt, status))
