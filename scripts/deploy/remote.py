"""极简 SSH 执行/传输工具（paramiko），用于把本地改动部署到远端服务器。

用法：
    $env:SSH_PASS="密码"
    python remote.py run "hostname && docker ps"
    python remote.py put "本地文件" "/远端/路径"
    python remote.py get "/远端/路径" "本地文件"
"""
import os
import sys

import paramiko

HOST = os.environ.get("SSH_HOST", "8.217.145.246")
USER = os.environ.get("SSH_USER", "root")
PASS = os.environ.get("SSH_PASS", "")
PORT = int(os.environ.get("SSH_PORT", "22"))


def connect():
    client = paramiko.SSHClient()
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())
    client.connect(
        HOST, port=PORT, username=USER, password=PASS,
        timeout=20, banner_timeout=30, auth_timeout=30,
        look_for_keys=False, allow_agent=False,
    )
    return client


def run(client, command):
    stdin, stdout, stderr = client.exec_command(command, timeout=1800, get_pty=True)
    stdin.close()
    out = stdout.read().decode("utf-8", "replace")
    err = stderr.read().decode("utf-8", "replace")
    code = stdout.channel.recv_exit_status()
    sys.stdout.write(out)
    if err.strip():
        sys.stdout.write("\n[stderr]\n" + err)
    sys.stdout.write(f"\n[exit {code}]\n")
    return code


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 2
    client = connect()
    try:
        action = sys.argv[1]
        if action == "run":
            return run(client, sys.argv[2])
        if action == "put":
            sftp = client.open_sftp()
            sftp.put(sys.argv[2], sys.argv[3])
            size = sftp.stat(sys.argv[3]).st_size
            sftp.close()
            print(f"[ok] uploaded {sys.argv[2]} -> {sys.argv[3]} ({size} bytes)")
            return 0
        if action == "get":
            sftp = client.open_sftp()
            sftp.get(sys.argv[2], sys.argv[3])
            sftp.close()
            print(f"[ok] downloaded {sys.argv[2]} -> {sys.argv[3]}")
            return 0
        print(__doc__)
        return 2
    finally:
        client.close()


if __name__ == "__main__":
    sys.exit(main())
