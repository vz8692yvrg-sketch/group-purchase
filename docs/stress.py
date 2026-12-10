# -*- coding: utf-8 -*-
"""并发压测：200 线程抢 1000 库存，校验不超卖 + 缓存击穿只回源一次"""
import io, os, re, subprocess, sys, time, json
from concurrent.futures import ThreadPoolExecutor
import requests

BASE = "http://localhost:8080"
MYSQL = r"D:\app\app2\Server\bin\mysql.exe"
WORK = os.path.dirname(os.path.abspath(__file__))
ACT_ID = 100
USERS = 1000

requests.adapters.DEFAULT_RETRIES = 0
sess = requests.Session()


def sql(stmt):
    if len(stmt) > 6000:
        # 超长语句走临时文件，规避 Windows 命令行长度限制
        f = os.path.join(WORK, "_tmp_stress.sql")
        io.open(f, "w", encoding="utf-8").write(stmt + ";\n")
        arg = "source " + f.replace("\\", "/")
    else:
        arg = stmt
    p = subprocess.run([MYSQL, "-uroot", "-p123456", "--default-character-set=utf8mb4",
                        "-D", "group_purchase", "-N", "-B", "-e", arg],
                       capture_output=True, text=True, encoding="utf-8")
    if p.returncode != 0:
        print(p.stderr)
    return p.stdout.strip()


def prepare():
    redis_cli = r"D:\app\app2\Redis\Redis-7.4.11-Windows-x64-msys2-with-Service\redis-cli.exe"
    for key in ("gp:activity:stock:%d" % ACT_ID, "gp:activity:buyers:%d" % ACT_ID,
                "gp:activity:lock:%d" % ACT_ID, "gp:activity:detail:%d" % ACT_ID,
                "gp:metric:rebuild:%d" % ACT_ID, "gp:activity:null:%d" % ACT_ID):
        subprocess.run([redis_cli, "DEL", key], capture_output=True)

    # 取演示账号的密码哈希，压测账号复用 123456
    data_sql = io.open(r"D:\group-purchase\server\src\main\resources\db\data.sql", encoding="utf-8").read()
    pwd = re.search(r"'(\$2a\$10\$[^']+)'", data_sql).group(1)

    sql("DELETE FROM stock_log WHERE activity_id = %d" % ACT_ID)
    sql("DELETE FROM group_order WHERE activity_id = %d" % ACT_ID)
    sql("DELETE FROM group_activity WHERE id = %d" % ACT_ID)
    sql(f"INSERT INTO group_activity(id, product_id, pickup_point_id, group_price, target_count, "
        f"limit_per_user, start_time, end_time, stock, sold, status, version) VALUES "
        f"({ACT_ID}, 1, 1, 9.90, 2, 1, '2026-12-01 00:00:00', '2026-12-31 23:59:59', 1000, 0, 1, 0)")

    sql("DELETE ur FROM sys_user_role ur JOIN sys_user u ON u.id = ur.user_id WHERE u.username LIKE 'stress%'")
    sql("DELETE FROM sys_user WHERE username LIKE 'stress%'")
    rows = ",".join(f"('stress{i:04d}','{pwd}','137{i:08d}','压测用户{i}',1)" for i in range(1, USERS + 1))
    sql("INSERT INTO sys_user(username, password, phone, real_name, status) VALUES " + rows)
    sql("INSERT INTO sys_user_role(user_id, role_id) SELECT id, 1 FROM sys_user WHERE username LIKE 'stress%'")
    # 用固定 id 便于回溯
    print("压测数据就绪：活动 %d 库存 1000，用户 %d 个" % (ACT_ID, USERS))


def login_batch():
    names = ["stress%04d" % i for i in range(1, USERS + 1)]
    tokens = {}

    def one(name):
        try:
            r = sess.post(BASE + "/api/auth/login",
                          json={"username": name, "password": "123456"}, timeout=30).json()
            if r.get("code") == 0:
                return name, r["data"]["accessToken"]
        except Exception:
            pass
        return name, None

    t0 = time.time()
    with ThreadPoolExecutor(max_workers=32) as pool:
        for name, tk in pool.map(one, names):
            tokens[name] = tk
    ok = sum(1 for v in tokens.values() if v)
    print("登录完成：%d/%d 成功，耗时 %.1fs" % (ok, USERS, time.time() - t0))
    return [tk for tk in tokens.values() if tk]


def order(token):
    try:
        r = requests.post(BASE + "/api/orders",
                          json={"activityId": ACT_ID, "quantity": 1},
                          headers={"Authorization": "Bearer " + token}, timeout=30)
        return r.status_code, r.json().get("code")
    except Exception as e:
        return -1, str(e)


def stress(tokens):
    t0 = time.time()
    results = []
    with ThreadPoolExecutor(max_workers=200) as pool:
        for res in pool.map(order, tokens):
            results.append(res)
    cost = time.time() - t0
    ok = sum(1 for _, code in results if code == 0)
    fail = {}
    for _, code in results:
        if code != 0:
            fail[str(code)] = fail.get(str(code), 0) + 1
    print("压测完成：请求 %d，成功 %d，失败分布 %s，耗时 %.2fs，QPS %.0f"
          % (len(results), ok, fail, cost, len(results) / cost))
    return ok, cost


def verify(ok):
    row = sql("SELECT stock, sold FROM group_activity WHERE id = %d" % ACT_ID).split("\t")
    stock, sold = int(row[0]), int(row[1])
    orders = int(sql("SELECT COUNT(*) FROM group_order WHERE activity_id = %d" % ACT_ID))
    paid = int(sql("SELECT COUNT(*) FROM group_order WHERE activity_id = %d AND status <> 4" % ACT_ID))
    print("校验：活动 sold=%d，实际订单=%d，成功请求=%d，库存字段=%d（不再递减，以 sold 计）"
          % (sold, orders, ok, stock))
    print("结论：%s" % ("一致，无超卖" if sold == ok == orders and stock >= 0 else "不一致，需排查"))


def stampede():
    """热点 key 过期瞬间 100 并发，验证只回源一次"""
    import subprocess as sp
    cli = r"D:\app\app2\Redis\Redis-7.4.11-Windows-x64-msys2-with-Service\redis-cli.exe"
    sp.run([cli, "DEL", "gp:activity:detail:%d" % ACT_ID], capture_output=True)
    sp.run([cli, "DEL", "gp:metric:rebuild:%d" % ACT_ID], capture_output=True)
    sp.run([cli, "DEL", "gp:activity:lock:%d" % ACT_ID], capture_output=True)

    def hit(_):
        try:
            r = requests.get(BASE + "/api/activities/%d" % ACT_ID, timeout=30)
            return r.status_code
        except Exception:
            return -1

    t0 = time.time()
    with ThreadPoolExecutor(max_workers=100) as pool:
        codes = list(pool.map(hit, range(100)))
    metric = sp.run([cli, "GET", "gp:metric:rebuild:%d" % ACT_ID],
                    capture_output=True, text=True).stdout.strip()
    print("击穿测试：100 并发请求，耗时 %.2fs，HTTP 状态分布 %s，数据库回源次数=%s"
          % (time.time() - t0, {c: codes.count(c) for c in set(codes)}, metric or "0"))


if __name__ == "__main__":
    prepare()
    tk = login_batch()
    ok, _ = stress(tk)
    verify(ok)
    stampede()
