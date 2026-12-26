package com.jublaut.tinderbot;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.api.objects.Message;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two users talk to the bot at the same time. Each must keep their own mode,
 * questionnaire answers and celebrity dialog.
 */
class TinderBoltAppTest {

    private static final long ANNA = 1L;
    private static final long BOB = 2L;

    /** Records what the model was asked; answers with a fixed reply. */
    static class FakeGpt extends ChatGPTService {
        final List<List<com.plexpt.chatgpt.entity.chat.Message>> requests = new ArrayList<>();

        @Override
        protected com.plexpt.chatgpt.entity.chat.Message complete(List<com.plexpt.chatgpt.entity.chat.Message> messages) {
            requests.add(new ArrayList<>(messages));
            return com.plexpt.chatgpt.entity.chat.Message.ofAssistant("reply #" + requests.size());
        }

        List<com.plexpt.chatgpt.entity.chat.Message> lastRequest() {
            return requests.get(requests.size() - 1);
        }
    }

    /** The bot with Telegram I/O replaced by an in-memory log of "user: text" lines. */
    static class TestBot extends TinderBoltApp {
        long user;
        String text = "";
        String button = "";
        final List<String> sent = new ArrayList<>();

        TestBot(ChatGPTService gpt) {
            super("test_bot", "test-token", gpt);
        }

        void type(long user, String text) {
            this.user = user;
            this.text = text;
            this.button = "";
            onUpdateEventReceived(null);
        }

        void press(long user, String button) {
            this.user = user;
            this.text = "";
            this.button = button;
            onUpdateEventReceived(null);
        }

        String lastSentTo(long user) {
            String prefix = user + ": ";
            for (int i = sent.size() - 1; i >= 0; i--)
                if (sent.get(i).startsWith(prefix)) return sent.get(i).substring(prefix.length());
            return null;
        }

        @Override public Long getCurrentChatId() { return user; }
        @Override public String getMessageText() { return text; }
        @Override public String getCallbackQueryButtonKey() { return button; }
        @Override public Message sendTextMessage(String t) { sent.add(user + ": " + t); return new Message(); }
        @Override public Message sendPhotoMessage(String key) { sent.add(user + ": [photo " + key + "]"); return new Message(); }
        @Override public Message sendTextButtonsMessage(String t, String... buttons) { sent.add(user + ": " + t); return new Message(); }
        @Override public void updateTextMessage(Message m, String t) { sent.add(user + ": " + t); }
        @Override public void showMainMenu(String... commands) { }
    }

    private FakeGpt gpt;
    private TestBot bot;

    @BeforeEach
    void setUp() {
        gpt = new FakeGpt();
        bot = new TestBot(gpt);
    }

    @Test
    void another_user_switching_mode_does_not_break_a_questionnaire() {
        bot.type(ANNA, "/profile");
        bot.type(BOB, "/date");          // Bob changes his own mode in between

        bot.type(ANNA, "Anna");

        assertEquals("Age:", bot.lastSentTo(ANNA), "Anna is still in /profile and gets the next question");
        assertEquals(DialogMode.DATE, sessionOf(BOB).mode);
        assertEquals(DialogMode.PROFILE, sessionOf(ANNA).mode);
    }

    @Test
    void questionnaire_answers_stay_with_their_user() {
        bot.type(ANNA, "/profile");
        bot.type(BOB, "/opener");
        String[] annaAnswers = {"Anna", "30", "London", "Data engineer", "Climbing", "Something serious"};
        String[] bobMatch = {"Kate", "28", "Paris", "Designer", "Cinema", "Fun"};
        for (int i = 0; i < 6; i++) {
            bot.type(ANNA, annaAnswers[i]);
            bot.type(BOB, bobMatch[i]);
        }

        // The model is called once per finished questionnaire: Anna first, then Bob
        assertEquals(2, gpt.requests.size());
        String annaProfile = gpt.requests.get(0).get(1).getContent();
        String bobOpener = gpt.requests.get(1).get(1).getContent();

        assertTrue(annaProfile.contains("Name: Anna") && annaProfile.contains("Location: London"), annaProfile);
        assertFalse(annaProfile.contains("Kate"), "Bob's answers must not leak into Anna's profile");
        assertTrue(bobOpener.contains("Name: Kate") && bobOpener.contains("Location: Paris"), bobOpener);
        assertFalse(bobOpener.contains("Anna"), "the opener is about Bob's match, not about Anna");

        assertTrue(gpt.requests.get(0).get(0).getContent().startsWith(MultiSessionTelegramBot.loadPrompt("profile")));
        assertTrue(gpt.requests.get(1).get(0).getContent().startsWith(MultiSessionTelegramBot.loadPrompt("opener")));
    }

    @Test
    void celebrity_dialogs_keep_separate_histories() {
        bot.type(ANNA, "/date");
        bot.press(ANNA, "date_gosling");
        bot.type(BOB, "/date");
        bot.press(BOB, "date_hardy");

        bot.type(ANNA, "Hi Ryan!");
        bot.type(BOB, "Hey Tom");
        bot.type(ANNA, "Coffee on Friday?");

        List<com.plexpt.chatgpt.entity.chat.Message> annaLast = gpt.lastRequest();
        assertTrue(annaLast.get(0).getContent().startsWith(MultiSessionTelegramBot.loadPrompt("date_gosling")));
        List<String> annaTexts = annaLast.stream().map(com.plexpt.chatgpt.entity.chat.Message::getContent).toList();
        // system prompt, Anna's first message, the reply to it, Anna's second message
        assertEquals(4, annaTexts.size(), annaTexts.toString());
        assertEquals("Hi Ryan!", annaTexts.get(1));
        assertEquals("reply #1", annaTexts.get(2));
        assertEquals("Coffee on Friday?", annaTexts.get(3));
        assertFalse(annaTexts.contains("Hey Tom"), "Bob's message must not appear in Anna's dialog");
    }

    @Test
    void every_prompt_asks_for_english_replies() {
        bot.type(ANNA, "/gpt");
        bot.type(ANNA, "Привет, как дела?");

        assertTrue(gpt.lastRequest().get(0).getContent().endsWith(ChatGPTService.ENGLISH_ONLY));
    }

    @Test
    void typing_in_date_mode_before_picking_someone_asks_to_pick() {
        bot.type(ANNA, "/date");
        bot.type(ANNA, "hello?");

        assertEquals("Pick someone from the list first 😉", bot.lastSentTo(ANNA));
        assertTrue(gpt.requests.isEmpty(), "no API call without a chosen persona");
    }

    private UserSession sessionOf(long user) {
        bot.user = user;
        return bot.session();
    }
}
