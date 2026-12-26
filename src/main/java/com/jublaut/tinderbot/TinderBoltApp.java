package com.jublaut.tinderbot;

import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.objects.Message;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class TinderBoltApp extends MultiSessionTelegramBot {
    public static final String TELEGRAM_BOT_NAME = "TgTinderHelper_Bot";
    public static final String TELEGRAM_BOT_TOKEN = System.getenv("TELEGRAM_BOT_TOKEN");
    public static final String OPEN_AI_TOKEN = System.getenv("OPENAI_API_KEY");
    public static final String OPEN_AI_MODEL = System.getenv("OPENAI_MODEL"); // optional, defaults to gpt-4o-mini

    /** One session per Telegram user, so users never share mode, answers or chat history. */
    private final Map<Long, UserSession> sessions = new ConcurrentHashMap<>();

    private final ChatGPTService gptService;

    public TinderBoltApp() {
        this(TELEGRAM_BOT_NAME, TELEGRAM_BOT_TOKEN, new ChatGPTService(OPEN_AI_TOKEN, OPEN_AI_MODEL));
    }

    TinderBoltApp(String name, String token, ChatGPTService gptService) {
        super(name, token);
        this.gptService = gptService;
    }

    /** Session of the user who sent the current update. */
    UserSession session() {
        return sessions.computeIfAbsent(getCurrentChatId(), id -> new UserSession());
    }

    @Override
    public void onUpdateEventReceived(Update update) {
        String message = getMessageText();
        UserSession s = session();

        switch (message) {
            case "/start" -> {
                s.mode = DialogMode.MAIN;
                showMainMenu(
                        "Main menu", "/start",
                        "Tinder profile generation 😎", "/profile",
                        "Introduction message 🥰", "/opener",
                        "Texting on your behalf 😈", "/message",
                        "Texting with stars 🔥", "/date",
                        "Ask ChatGPT 🧠", "/gpt"
                );

                sendTextMessage(loadMessage("main"));
                sendPhotoMessage("main");
                return;
            }

            case "/gpt" -> {
                s.mode = DialogMode.GPT;
                sendTextMessage(loadMessage("gpt"));
                sendPhotoMessage("gpt");
                return;
            }

            case "/date" -> {
                s.mode = DialogMode.DATE;
                s.gptHistory.clear();

                sendPhotoMessage("date");
                sendTextButtonsMessage(loadMessage("date"),
                        "Ariana Grande 🔥", "date_grande",
                        "Margot Robbie 🔥🔥", "date_robbie",
                        "Zendaya 🔥🔥🔥", "date_zendaya",
                        "Ryan Gosling 😎", "date_gosling",
                        "Tom Hardy 😎😎", "date_hardy");
                return;
            }

            case "/message" -> {
                s.mode = DialogMode.MESSAGE;
                s.chat = new ArrayList<>();

                sendPhotoMessage("message");
                sendTextButtonsMessage(loadMessage("message"),
                        "Next message", "message_next",
                        "Ask for a date", "message_date");
                return;
            }

            case "/profile" -> {
                s.mode = DialogMode.PROFILE;
                s.myInfo = new UserInfo();
                s.questionNumber = 1;

                sendPhotoMessage("profile");
                sendTextMessage(loadMessage("profile"));
                sendTextMessage("What is your name?");
                return;
            }

            case "/opener" -> {
                s.mode = DialogMode.OPENER;
                s.partnerInfo = new UserInfo();
                s.questionNumber = 1;

                sendPhotoMessage("opener");
                sendTextMessage(loadMessage("opener"));
                sendTextMessage("What is their name?");
                return;
            }
        }

        switch (s.mode) {
            case GPT -> {
                Message msg = sendTextMessage("Typing...");
                String answer = gptService.sendMessage(loadPrompt("gpt"), message);
                updateTextMessage(msg, answer);
            }

            case DATE -> {
                String query = getCallbackQueryButtonKey();

                if (query.startsWith("date_")) {
                    sendPhotoMessage(query);
                    gptService.startDialog(s.gptHistory, loadPrompt(query));
                    return;
                }

                if (s.gptHistory.isEmpty()) {
                    sendTextMessage("Pick someone from the list first 😉");
                    return;
                }

                Message msg = sendTextMessage("Typing...");
                String answer = gptService.continueDialog(s.gptHistory, message);
                updateTextMessage(msg, answer);
            }

            case MESSAGE -> {
                String query = getCallbackQueryButtonKey();

                if (query.startsWith("message_")) {
                    String history = String.join("\n\n", s.chat);

                    Message msg = sendTextMessage("Typing...");
                    String answer = gptService.sendMessage(loadPrompt(query), history);
                    updateTextMessage(msg, answer);
                    return;
                }

                s.chat.add(message);
            }

            case PROFILE -> {
                if (s.questionNumber <= 6) {
                    askQuestion(s, message, s.myInfo, "profile");
                }
            }

            case OPENER -> {
                if (s.questionNumber <= 6) {
                    askQuestion(s, message, s.partnerInfo, "opener");
                }
            }
        }
    }

    private void askQuestion(UserSession s, String message, UserInfo user, String profileName) {
        switch (s.questionNumber) {
            case 1 -> {
                user.name = message;
                s.questionNumber = 2;
                sendTextMessage("Age:");
            }

            case 2 -> {
                user.age = message;
                s.questionNumber = 3;
                sendTextMessage("Location:");
            }

            case 3 -> {
                user.city = message;
                s.questionNumber = 4;
                sendTextMessage("Occupation:");
            }

            case 4 -> {
                user.occupation = message;
                s.questionNumber = 5;
                sendTextMessage("Hobby:");
            }

            case 5 -> {
                user.hobby = message;
                s.questionNumber = 6;
                sendTextMessage("Purpose on Tinder:");
            }

            case 6 -> {
                user.goals = message;
                s.questionNumber = 7; // questionnaire finished
                Message msg = sendTextMessage("Typing...");
                String answer = gptService.sendMessage(loadPrompt(profileName), user.toString());
                updateTextMessage(msg, answer);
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
