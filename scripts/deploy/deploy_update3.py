# -*- coding: utf-8 -*-
"""第三批（2026-12-11 限时限量口径）上传脚本。

用法（PowerShell）：
    $env:SSH_PASS="口令"
    python scripts\\deploy\\deploy_update3.py probe
    python scripts\\deploy\\deploy_update3.py jar      # 备份旧 jar -> 覆盖 -> 重启
    python scripts\\deploy\\deploy_update3.py web      # 备份 index.html -> 覆盖静态文件
    python scripts\\deploy\\deploy_update3.py sql      # 跑 04 归一化脚本
    python scripts\\deploy\\deploy_update3.py verify

只依赖 paramiko；所有远端路径在 probe 输出里确认后再执行写操作。
"""
import os
import posixpath
import sys

import paramiko

HOST = os.environ.get("SSH_HOST", "8.217.145.246")
USER = os.environ.get("SSH_USER", "root")
PASS = os.environ.get("SSH_PASS", "")
PORT = int(os.environ.get("SSH_PORT", "22"))

LOCAL_REL = os.path.join("release", "update-20261211-3")
LOCAL_JAR = os.path.join(LOCAL_REL, "server", "group-purchase-server-1.0.0.jar")
LOCAL_WEB = os.path.join(LOCAL_REL, "web")
LOCAL_SQL = os.path.join(LOCAL_REL, "sql", "04_normalize_order_state.sql")

REMOTE_TMP = "/opt/gp/tmp_update3"
DB_ROOT_PASS = os.environ.get("DB_ROOT_PASS", "123456")


def client():
    c = paramiko.SSHClient()
    c.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    c.connect(
        HOST, port=PORT, username=USER, password=PASS,
        timeout=20, banner_timeout=30, auth_timeout=30,
        look_for_keys=False, allow_agent=False,
    )
    return c


def run(c, cmd):
    _, out, err = c.exec_command(cmd, timeout=1800, get_pty=True)
    o = out.read().decode("utf-8", "replace")
    e = err.read().decode("utf-8", "replace")
    code = out.channel.recv_exit_status()
    if o.strip():
        print(o.rstrip())
    if e.strip():
        print("[stderr]", e.rstrip())
    if code:
        print(f"[exit {code}] {cmd}")
    return code, o


def probe(c):
    run(c, "hostname; uname -a | cut -c1-80; echo ---; ls -1 /www/wwwroot 2>/dev/null; echo ---")
    run(c, "ps -eo pid,etime,args | grep -E 'java -jar|group-purchase' | grep -v grep")
    run(c, "systemctl list-units --type=service --state=running 2>/dev/null | grep -iE 'java|gp|group' ; echo ---")
    run(c, "ls -l /opt/gp 2>/dev/null; echo ---; ls -l /www/wwwroot/*/index.html 2>/dev/null; echo ---")
    run(c, "which docker && docker ps --format '{{.Names}} {{.Image}} {{.Status}}' 2>/dev/null; echo ---; "
           "ss -lntp 2>/dev/null | grep -E ':8088|:80 ' | head -5")


def put_dir(c, local_dir, remote_dir):
    sftp = c.open_sftp()

    def ensure(d):
        try:
            sftp.stat(d)
        except IOError:
            sftp.mkdir(d)

    ensure(remote_dir)
    count = 0
    for root, _dirs, files in os.walk(local_dir):
        rel = os.path.relpath(root, local_dir).replace("\\", "/")
        target = remote_dir if rel == "." else posixpath.join(remote_dir, rel)
        ensure(target)
        for f in files:
            sftp.put(os.path.join(root, f), posixpath.join(target, f))
            count += 1
    sftp.close()
    print(f"[ok] {count} files -> {remote_dir}")


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    if not PASS:
        print("SSH_PASS 未设置")
        return 2
    mode = sys.argv[1]
    c = client()
    try:
        if mode == "probe":
            probe(c)
        elif mode == "jar":
            site_jar = os.environ.get("SITE_JAR", "")
            if not site_jar:
                print("请先 probe，然后用 $env:SITE_JAR 指定服务器上的 jar 绝对路径")
                return 2
            sftp = c.open_sftp()
            run(c, f"mkdir -p {REMOTE_TMP}")
            tmp = posixpath.join(REMOTE_TMP, "group-purchase-server-1.0.0.jar")
            sftp.put(LOCAL_JAR, tmp)
            print("[ok] uploaded jar to", tmp)
            sftp.close()
            stamp = "$(date +%Y%m%d_%H%M%S)"
            run(c, f"cp -a {site_jar} {site_jar}.bak_${stamp} && ls -l {site_jar}*")
            run(c, f"mv -f {tmp} {site_jar} && ls -l {site_jar}")
            svc = os.environ.get("SERVICE_NAME", "")
            if svc:
                run(c, f"systemctl restart {svc}; sleep 5; systemctl is-active {svc}")
            else:
                print("未设置 SERVICE_NAME，jar 已就位，请手动重启后端进程")
        elif mode == "web":
            site_root = os.environ.get("SITE_ROOT", "")
            if not site_root:
                print("请先 probe，然后用 $env:SITE_ROOT 指定站点根目录")
                return 2
            run(c, f"cp -a {site_root}/index.html {site_root}/index.html.bak_$(date +%Y%m%d_%H%M%S)")
            put_dir(c, LOCAL_WEB, site_root)
            run(c, f"ls -l {site_root} | head -20")
        elif mode == "sql":
            sftp = c.open_sftp()
            run(c, f"mkdir -p {REMOTE_TMP}")
            tmp = posixpath.join(REMOTE_TMP, "04_normalize_order_state.sql")
            sftp.put(LOCAL_SQL, tmp)
            sftp.close()
            run(c, f"mysql -uroot -p'{DB_ROOT_PASS}' --default-character-set=utf8mb4 "
                   f"group_purchase < {tmp}")
        elif mode == "verify":
            run(c, "curl -s http://127.0.0.1/ | grep -o 'index-[A-Za-z0-9_-]*\\.js' | head -1")
            run(c, "ss -lntp 2>/dev/null | grep 8088 | head -3")
            run(c, "curl -s -o /dev/null -w '%{http_code}\\n' http://127.0.0.1/doc.html")
        else:
            print(__doc__)
    finally:
        c.close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
