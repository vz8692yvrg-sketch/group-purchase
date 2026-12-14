#!/bin/sh
set -e
cd /opt/gp/app
docker compose build server web
docker compose up -d --force-recreate --no-deps server web
echo "ALL_DONE"