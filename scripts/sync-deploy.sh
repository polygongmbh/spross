#!/bin/sh
# Build the sync server and (re)deploy it to its host — usage: --help.
usage() { cat <<'EOF'
Usage: scripts/sync-deploy.sh [options] [HOST]

Builds the sync server (./gradlew :server:installDist), copies it with server/deploy/
to HOST:/srv/spross-sync/ (HOST defaults to poly1, an ssh alias), rebuilds and restarts
that one container, and waits for its health check. Touches no other container.
The SMTP settings live in HOST:/srv/spross-sync/.env, created empty (the dev mode,
codes in `docker logs spross-sync`) and never overwritten.

  --caddy       also add server/deploy/Caddyfile.site to /srv/Caddyfile if it is not there:
                dated backup beside it, `caddy validate`, then `caddy reload` in srv-caddy-1
  --no-build    ship the last build, skip Gradle
  -h, --help    this text

What runs there and why: docs/sync.md § Server.
EOF
}
set -eu
cd "$(dirname "$0")/.."

HOST=poly1
CADDY=0
BUILD=1
while [ $# -gt 0 ]; do
  case "$1" in
    --caddy) CADDY=1 ;;
    --no-build) BUILD=0 ;;
    -h|--help) usage; exit 0 ;;
    -*) echo "sync-deploy.sh: unknown option $1 (see --help)" >&2; exit 2 ;;
    *) HOST=$1 ;;
  esac
  shift
done

DIR=/srv/spross-sync
SITE=spross-sync.polygon.gmbh

[ "$BUILD" = 1 ] && ./gradlew --console=plain -q :server:installDist
[ -x server/build/install/server/bin/server ] || { echo "no build in server/build/install — drop --no-build" >&2; exit 1; }

# why: the mail settings live in .env on the host alone — created empty (dev mode) and never overwritten.
ssh "$HOST" "mkdir -p $DIR/data && chown 10001 $DIR/data && touch $DIR/.env && chmod 600 $DIR/.env"
rsync -a --delete server/build/install/server/ "$HOST:$DIR/server/"
rsync -a server/deploy/Dockerfile server/deploy/docker-compose.yml "$HOST:$DIR/"
ssh "$HOST" "cd $DIR && docker compose -p spross-sync up -d --build --remove-orphans spross-sync"

for _ in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
  if ssh "$HOST" "wget -qO- http://127.0.0.1:3520/healthz" >/dev/null 2>&1; then
    echo "spross-sync is up on $HOST"
    break
  fi
  sleep 2
done
ssh "$HOST" "wget -qO- http://127.0.0.1:3520/healthz" >/dev/null 2>&1 || { echo "spross-sync did not come up — ssh $HOST docker logs spross-sync" >&2; exit 1; }

if [ "$CADDY" = 1 ]; then
  if ssh "$HOST" "grep -q '^$SITE ' /srv/Caddyfile"; then
    echo "Caddyfile already serves $SITE"
  else
    BACKUP=/srv/Caddyfile.bak-$(date +%Y%m%d-%H%M%S)
    ssh "$HOST" "cp /srv/Caddyfile $BACKUP"
    # why: appended in place — the file is bind-mounted into srv-caddy-1, and a new inode would not reach it.
    ssh "$HOST" "cat >> /srv/Caddyfile" < server/deploy/Caddyfile.site
    if ssh "$HOST" "docker exec srv-caddy-1 caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile" >/dev/null; then
      ssh "$HOST" "docker exec srv-caddy-1 caddy reload --config /etc/caddy/Caddyfile --adapter caddyfile"
      echo "Caddy serves $SITE (backup: $BACKUP)"
    else
      ssh "$HOST" "cat $BACKUP > /srv/Caddyfile"
      echo "caddy validate failed — /srv/Caddyfile restored from $BACKUP" >&2
      exit 1
    fi
  fi
fi
