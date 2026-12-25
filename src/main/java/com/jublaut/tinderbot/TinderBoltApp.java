package com.jublaut.tinderbot;

import com.jublaut.tinderbot.ChatGPTService;
import com.jublaut.tinderbot.DialogMode;
import com.jublaut.tinderbot.MultiSessionTelegramBot;
import com.jublaut.tinderbot.UserInfo;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.objects.*;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.util.ArrayList;
import java.util.List;

public class TinderBoltApp extends MultiSessionTelegramBot {
    public static final String TELEGRAM_BOT_NAME = "TgTinderHelper_Bot";
    public static final String TELEGRAM_BOT_TOKEN = System.getenv("TELEGRAM_BOT_TOKEN");
    public static final String OPEN_AI_TOKEN = System.getenv("OPENAI_API_KEY");
    public static final String OPEN_AI_MODEL = System.getenv("OPENAI_MODEL"); // optional, defaults to gpt-4o-mini
    public DialogMode mode = DialogMode.MAIN;
    private List<String> chat;
    private UserInfo myInfo;
    private UserInfo partnerInfo;
    private int questionNumber;

    public ChatGPTService gptService = new ChatGPTService(OPEN_AI_TOKEN, OPEN_AI_MODEL);

    public TinderBoltApp() {
        super(TELEGRAM_BOT_NAME, TELEGRAM_BOT_TOKEN);
    }

    @Override
    public void onUpdateEventReceived(Update update) {

        String message = getMessageText();

        switch (message) {
            case "/start" -> {
                mode = DialogMode.MAIN;
                showMainMenu(
                        "Main menu", "/start",
                        "Tinder profile generation \uD83D\uDE0E", "/profile",
                        "Introduction message \uD83E\uDD70", "/opener",
                        "Texting on your behalf \uD83D\uDE08", "/message",
                        "Texting with stars \uD83D\uDD25", "/date",
                        "Ask ChatGPT \uD83E\uDDE0", "/gpt"
                );

                String menu = loadMessage("main");
                sendTextMessage(menu);
                sendPhotoMessage("main");
                return;
            }

            case "/gpt" -> {
                mode = DialogMode.GPT;

                String gptMessage = loadMessage("gpt");
                sendTextMessage(gptMessage);
                sendPhotoMessage("gpt");
                return;
            }

            case "/date" -> {
                mode = DialogMode.DATE;

                sendPhotoMessage("date");
                String dateMessage = loadMessage("date");

                sendTextButtonsMessage(dateMessage,
                        "Ariana Grande \uD83D\uDD25", "date_grande",
                        "Margot Robbie \uD83D\uDD25\uD83D\uDD25", "date_robbie",
                        "Zendaya \uD83D\uDD25\uD83D\uDD25\uD83D\uDD25", "date_zendaya",
                        "Ryan Gosling \uD83D\uDE0E", "date_gosling",
                        "Tom Hardy \uD83D\uDE0E\uD83D\uDE0E", "date_hardy");
                return;
            }

            case "/message" -> {
                mode = DialogMode.MESSAGE;

                sendPhotoMessage("message");
                String gptMessageHelper = loadMessage("message");
                sendTextButtonsMessage(gptMessageHelper,
                        "Next message", "message_next",
                        "Ask for a date", "message_date");

                chat = new ArrayList<>();
                return;
            }

            case "/profile" -> {
                mode = DialogMode.PROFILE;

                sendPhotoMessage("profile");
                String profileMessage = loadMessage("profile");
                sendTextMessage(profileMessage);

                myInfo = new UserInfo();
                questionNumber = 1;
                sendTextMessage("What is your name?");
                return;
            }

            case "/opener" -> {
                mode = DialogMode.OPENER;

                sendPhotoMessage("opener");
                String openerMessage = loadMessage("opener");
                sendTextMessage(openerMessage);

                partnerInfo = new UserInfo();
                questionNumber = 1;
                sendTextMessage("What is their name?");

                return;
            }
        }

        switch (mode) {
            case GPT -> {
                Message msg = sendTextMessage("Typing...");
                String prompt = loadPrompt("gpt");
                String answer = gptService.sendMessage(prompt, message);
                updateTextMessage(msg, answer);
            }

            case DATE -> {
                String query = getCallbackQueryButtonKey();

                if (query.startsWith("date_")) {
                    sendPhotoMessage(query);
                    String prompt = loadPrompt(query);
                    gptService.setPrompt(prompt);
                    return;
                }

                Message msg = sendTextMessage("Typing...");
                String answer = gptService.addMessage(message);
                updateTextMessage(msg, answer);
            }

            case MESSAGE -> {
                String query = getCallbackQueryButtonKey();

                if (query.startsWith("message_")) {
                    String prompt = loadPrompt(query);
                    String history = String.join("\n\n", chat);

                    Message msg = sendTextMessage("Typing...");

                    String answer = gptService.sendMessage(prompt, history);
                    updateTextMessage(msg, answer);
                    return;
                }

                chat.add(message);
            }

            case PROFILE -> {
                if (questionNumber <= 6) {
                askQuestion(message, myInfo, "profile");
                }
            }

            case OPENER -> {
                if (questionNumber <= 6) {
                    askQuestion(message, partnerInfo, "opener");
                }
            }
        }
    }

    private void askQuestion(String message, UserInfo user, String profileName) {
        switch (questionNumber) {
            case 1 -> {
                user.name = message;
                questionNumber = 2;
                sendTextMessage("Age:");
                return;
            }

            case 2 -> {
                user.age = message;
                questionNumber = 3;
                sendTextMessage("Location:");
                return;
            }

            case 3 -> {
                user.city = message;
                questionNumber = 4;
                sendTextMessage("Occupation:");
                return;
            }

            case 4 -> {
                user.occupation = message;
                questionNumber = 5;
                sendTextMessage("Hobby:");
                return;
            }

            case 5 -> {
                user.hobby = message;
                questionNumber = 6;
                sendTextMessage("Purpose on Tinder:");
                return;
            }

            case 6 -> {
                user.goals = message;
                Message msg = sendTextMessage("Typing...");
                String prompt = loadPrompt(profileName);
                String answer = gptService.sendMessage(prompt, user.toString());
                updateTextMessage(msg, answer);
                return;
            }
        }
    }

    public static void main(String[] args) throws TelegramApiException {
        if (TELEGRAM_BOT_TOKEN == null || TELEGRAM_BOT_TOKEN.isBlank())
            throw new IllegalStateException("TELEGRAM_BOT_TOKEN is not set");
        TelegramBotsApi telegramBotsApi = new TelegramBotsApi(DefaultBotSession.class);
        telegramBotsApi.registerBot(new TinderBoltApp());
    }
}
