# TinderHelper bot

A Telegram bot that helps with online dating: it writes your profile, comes up with a first message, suggests what to text next and lets you practise asking someone out with a celebrity "match".

Built in Java with the Telegram Bot API and the OpenAI API. All prompts and replies are in English.

Live bot: [@TgTinderHelper_Bot](https://t.me/TgTinderHelper_Bot)

## What it does

| Command | What happens |
|---|---|
| `/start` | Main menu |
| `/profile` | Asks 6 quick questions about you and writes a Tinder bio |
| `/opener` | Asks 6 questions about your match and writes a first message |
| `/message` | Paste your chat, then get the next message or a date invite |
| `/date` | Practise texting with a celebrity persona, each with its own difficulty |
| `/gpt` | Ask ChatGPT anything |

## How it works

- `TinderBoltApp` is the bot itself. It keeps a simple state machine (`DialogMode`) so the same text means different things in different modes, and walks the user through the questionnaires step by step.
- Every Telegram user gets their own `UserSession` (mode, questionnaire answers, chat history), kept in a `ConcurrentHashMap` by chat id. The first version kept this state in shared fields, so two people using the bot at once could mix up each other's answers. `TinderBoltAppTest` simulates two users talking at the same time to make sure that can't happen again.
- `ChatGPTService` talks to the OpenAI Chat Completions API and keeps no state of its own. One-off requests (profile, opener, next message) send a system prompt plus one message. Celebrity dates pass in the user's own conversation history so the persona stays consistent.
- Every system prompt gets an "always reply in English" rule added in code, so the bot answers in English whatever language the user writes in.
- Prompts live in `src/main/resources/prompts`, bot texts in `src/main/resources/messages`, so you can change wording without touching code.
- Keys come from environment variables, nothing secret is stored in the repo.

## Run it locally

You need Java 17+, a Telegram bot token from [@BotFather](https://t.me/BotFather) and an OpenAI API key.

1. Copy `.env.example` to `.env` and fill in the values.
2. Load the variables and start the bot:

   ```bash
   set -a; source .env; set +a
   ./mvnw -q package        # also runs the tests
   java -jar target/tinderbot.jar
   ```

   Or in IntelliJ: Run → Edit Configurations → TinderBoltApp → Environment variables, and paste
   `TELEGRAM_BOT_TOKEN=...;OPENAI_API_KEY=...`

3. Open your bot in Telegram and send `/start`.

| Variable | Required | Default |
|---|---|---|
| `TELEGRAM_BOT_TOKEN` | yes | |
| `OPENAI_API_KEY` | yes | |
| `OPENAI_MODEL` | no | `gpt-4o-mini` |

## Deploy (Oracle Cloud Always Free VM)

The bot uses long polling, so it only needs outbound internet. No open ports, no domain.

1. Create an Always Free VM in Oracle Cloud with an **Ubuntu** image (VM.Standard.E2.1.Micro or an Ampere A1 shape both work) and download the SSH key.
2. In `.env` set `DEPLOY_HOST=ubuntu@<server-ip>` and `DEPLOY_SSH_KEY=~/path/to/key.key`, then run the first-time setup from your laptop:

   ```bash
   deploy/deploy.sh --setup
   ```

   This installs Java 17, creates a `tinderbot` system user and a systemd service.
3. If you have a local `.env`, setup already copied it to `/etc/tinderbot/tinderbot.env` (readable by root only). Otherwise put your keys there by hand:

   ```bash
   ssh -i ~/path/to/key.key ubuntu@<server-ip>
   sudo nano /etc/tinderbot/tinderbot.env
   ```

4. Build and ship the bot. Run this again after every change:

   ```bash
   deploy/deploy.sh
   ```

   You can also pass the host and key as arguments: `deploy/deploy.sh ubuntu@<server-ip> ~/path/to/key.key`.

Useful on the server: `sudo systemctl status tinderbot`, `sudo journalctl -u tinderbot -f` for logs, `sudo systemctl restart tinderbot` after editing keys.

Only one copy of the bot can run per token. Stop any local run before deploying, otherwise Telegram returns `409 Conflict`.

## Tech

Java 17 · Maven · JUnit 5 · systemd on Oracle Cloud · [TelegramBots](https://github.com/rubenlagus/TelegramBots) · [chatgpt-java](https://github.com/PlexPt/chatgpt-java) · OpenAI API

## Credits

The bot started as a course project from the JavaRush Java marathon. On top of that base I rewrote all prompts and bot texts in English, moved keys out of the code into environment variables, switched to a current OpenAI model, removed the course API proxy and fixed a few bugs (the opener used the wrong questionnaire, chat history was joined with a literal `/n/n`).
