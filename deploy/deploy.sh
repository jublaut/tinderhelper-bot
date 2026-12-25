#!/usr/bin/env bash
# Build the bot locally and ship it to the server.
# Usage:
#   deploy/deploy.sh                      host and key from DEPLOY_HOST / DEPLOY_SSH_KEY in .env
#   deploy/deploy.sh --setup              first-time server setup
#   deploy/deploy.sh ubuntu@<ip> [key]    override host and key
set -euo pipefail

cd "$(dirname "$0")/.."

SETUP=false
ARGS=()
for a in "$@"; do
  if [ "$a" = "--setup" ]; then SETUP=true; else ARGS+=("$a"); fi
done

# Read DEPLOY_* from .env without exporting the bot keys into this shell
env_value() { [ -f .env ] && grep -E "^$1=" .env | tail -1 | cut -d= -f2- || true; }

HOST="${ARGS[0]:-$(env_value DEPLOY_HOST)}"
KEY="${ARGS[1]:-$(env_value DEPLOY_SSH_KEY)}"
KEY="${KEY/#\~/$HOME}"

if [ -z "$HOST" ]; then
  echo "Set DEPLOY_HOST in .env (e.g. ubuntu@123.45.67.89) or pass it as the first argument." >&2
  exit 1
fi

SSH_OPTS=""
if [ -n "$KEY" ]; then SSH_OPTS="-i $KEY"; fi

if $SETUP; then
  # Upload bot keys from local .env (without DEPLOY_* lines), or the empty template
  TMP_ENV=$(mktemp)
  trap 'rm -f "$TMP_ENV"' EXIT
  if [ -f .env ]; then grep -v '^DEPLOY_' .env > "$TMP_ENV"; else cp .env.example "$TMP_ENV"; fi
  scp $SSH_OPTS deploy/tinderbot.service deploy/setup-server.sh "$HOST":/tmp/
  scp $SSH_OPTS "$TMP_ENV" "$HOST":/tmp/tinderbot.env.example
  ssh $SSH_OPTS "$HOST" "bash /tmp/setup-server.sh; rm -f /tmp/tinderbot.env.example"
  exit 0
fi

./mvnw -q -B clean package
scp $SSH_OPTS target/tinderbot.jar "$HOST":/tmp/tinderbot.jar
ssh $SSH_OPTS "$HOST" "sudo install -m 644 /tmp/tinderbot.jar /opt/tinderbot/tinderbot.jar && sudo systemctl restart tinderbot && sleep 5 && sudo systemctl --no-pager status tinderbot | head -5"
