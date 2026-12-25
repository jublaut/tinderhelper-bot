#!/usr/bin/env bash
# One-time server setup for an Ubuntu VM. Run on the server: bash setup-server.sh
set -euo pipefail

# 1 GB swap so a 1 GB RAM micro VM doesn't run out of memory during apt or JVM start
if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 1G /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  grep -q '^/swapfile' /etc/fstab || echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi

sudo apt-get update
sudo apt-get install -y openjdk-17-jre-headless

# System user without a login shell to run the bot
id tinderbot >/dev/null 2>&1 || sudo useradd --system --no-create-home --shell /usr/sbin/nologin tinderbot

sudo mkdir -p /opt/tinderbot /etc/tinderbot
sudo install -m 644 /tmp/tinderbot.service /etc/systemd/system/tinderbot.service

# Secrets file, readable by root only (systemd reads it before dropping to the tinderbot user)
if [ ! -f /etc/tinderbot/tinderbot.env ]; then
  sudo install -m 600 /tmp/tinderbot.env.example /etc/tinderbot/tinderbot.env
  grep -qE "^OPENAI_API_KEY=.+" /etc/tinderbot/tinderbot.env 2>/dev/null || sudo grep -qE "^OPENAI_API_KEY=.+" /etc/tinderbot/tinderbot.env || echo "Now fill in your keys: sudo nano /etc/tinderbot/tinderbot.env"
fi

sudo systemctl daemon-reload
sudo systemctl enable tinderbot
echo "Setup done. Run deploy/deploy.sh from your laptop to upload the bot."
