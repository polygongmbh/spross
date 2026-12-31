#!/bin/sh
# Assemble the Spross web app, and (re)deploy it beside the sync server — usage: --help.
usage() { cat <<'EOF'
Usage: scripts/web-app.sh [options] [HOST]

Builds the web app (./gradlew :webapp:jsBrowserDistribution) and assembles it in
web/app/build/site/: the page and its bundle, catalog.json (web/app/pack.py), the app's
chimes as sounds/, and catalog/audio/ — linked, not copied, for a local look:

  python3 -m http.server -d web/app/build/site 8766    # then open http://127.0.0.1:8766/

  --deploy      copy the site to HOST:/srv/spross-web/www (HOST defaults to poly1, an ssh alias),
                recordings as real files and byte for byte, and (re)start the one static container
                spross-web from web/app/deploy/. Touches no other container.
  --caddy       with --deploy: add web/app/deploy/Caddyfile.site to /srv/Caddyfile if it is not there —
                dated backup beside it, `caddy validate`, then `caddy reload` in srv-caddy-1 —
                which serves the app at https://spross-sync.polygon.gmbh/app/ and sends /signin (a phone's QR) to it
  --no-build    use the last Gradle build
  -h, --help    this text

What it serves and why: docs/design.md § The web app.
EOF
}
set -eu
cd "$(dirname "$0")/.."

HOST=poly1
DEPLOY=0
CADDY=0
BUILD=1
while [ $# -gt 0 ]; do
  case "$1" in
    --deploy) DEPLOY=1 ;;
    --caddy) CADDY=1 ;;
    --no-build) BUILD=0 ;;
    -h|--help) usage; exit 0 ;;
    -*) echo "web-app.sh: unknown option $1 (see --help)" >&2; exit 2 ;;
    *) HOST=$1 ;;
  esac
  shift
done

DIST=web/app/build/dist/js/productionExecutable
SITE=web/app/build/site
[ "$BUILD" = 1 ] && ./gradlew --console=plain -q :webapp:jsBrowserDistribution
[ -f "$DIST/spross-web.js" ] || { echo "no build in $DIST — drop --no-build" >&2; exit 1; }

rm -rf "$SITE"
mkdir -p "$SITE/catalog" "$SITE/sounds"
# why: the page from its sources, the bundle from Gradle — an edit to the page needs no Kotlin build.
cp web/app/src/jsMain/resources/* "$SITE/"
cp "$DIST/spross-web.js" "$SITE/"
python3 web/app/pack.py "$SITE/catalog.json"
# why: the app's own bytes, as the marketing site's drill plays them (scripts/build-web.sh).
cp apple/App/Resources/Sounds/*.wav "$SITE/sounds/"
ln -s "$(pwd)/catalog/audio" "$SITE/catalog/audio"
echo "$SITE ready"

[ "$DEPLOY" = 1 ] || exit 0

DIR=/srv/spross-web
NAME=spross-sync.polygon.gmbh
ssh "$HOST" "mkdir -p $DIR/www"
# why: --copy-links ships the recordings themselves; --checksum keeps an unchanged one from being sent again.
rsync -a --delete --copy-links --checksum "$SITE/" "$HOST:$DIR/www/"
rsync -a web/app/deploy/docker-compose.yml "$HOST:$DIR/"
ssh "$HOST" "cd $DIR && docker compose -p spross-web up -d --remove-orphans spross-web"

if [ "$CADDY" = 1 ]; then
  if ssh "$HOST" "grep -q '^$NAME/app' /srv/Caddyfile"; then
    echo "Caddyfile already serves $NAME/app"
  else
    BACKUP=/srv/Caddyfile.bak-$(date +%Y%m%d-%H%M%S)
    ssh "$HOST" "cp /srv/Caddyfile $BACKUP"
    # why: appended in place — the file is bind-mounted into srv-caddy-1, and a new inode would not reach it.
    ssh "$HOST" "cat >> /srv/Caddyfile" < web/app/deploy/Caddyfile.site
    if ssh "$HOST" "docker exec srv-caddy-1 caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile" >/dev/null; then
      ssh "$HOST" "docker exec srv-caddy-1 caddy reload --config /etc/caddy/Caddyfile --adapter caddyfile"
      echo "Caddy serves https://$NAME/app/ (backup: $BACKUP)"
    else
      ssh "$HOST" "cat $BACKUP > /srv/Caddyfile"
      echo "caddy validate failed — /srv/Caddyfile restored from $BACKUP" >&2
      exit 1
    fi
  fi
fi
