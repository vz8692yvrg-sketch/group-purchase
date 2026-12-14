#!/bin/sh
set -e
cd /opt/gp/app
docker compose build web
docker compose up -d --force-recreate --no-deps web
echo "ALL_DONE"