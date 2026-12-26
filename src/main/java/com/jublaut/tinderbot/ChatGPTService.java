package com.jublaut.tinderbot;

import com.plexpt.chatgpt.ChatGPT;
import com.plexpt.chatgpt.entity.chat.ChatCompletion;
import com.plexpt.chatgpt.entity.chat.ChatCompletionResponse;
import com.plexpt.chatgpt.entity.chat.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * Thin wrapper around the OpenAI chat API.
 * It keeps no conversation state itself: dialogs pass in the history that belongs
 * to one user, so one service instance can be shared by all users.
 */
public class ChatGPTService {
    private static final String DEFAULT_MODEL = "gpt-4o-mini";

    /** Appended to every system prompt so the model always answers in English. */
    static final String ENGLISH_ONLY =
            "\n\nAlways reply in English, even if the user writes in another language.";

    private final ChatGPT chatGPT;
    private final String model;

    public ChatGPTService(String apiKey, String model) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("OPENAI_API_KEY is not set");
        }
        this.model = (model == null || model.isBlank()) ? DEFAULT_MODEL : model;

        this.chatGPT = ChatGPT.builder()
                .apiKey(apiKey)
                .apiHost("https://api.openai.com/")
                .build()
                .init();
    }

    /** For tests: a service that never calls the API (override {@link #complete}). */
    protected ChatGPTService() {
        this.chatGPT = null;
        this.model = DEFAULT_MODEL;
    }

    /**
     * One-off request: a system prompt (context) plus a single question, no history kept.
     */
    public String sendMessage(String prompt, String question) {
        List<Message> messages = new ArrayList<>();
        messages.add(Message.ofSystem(prompt + ENGLISH_ONLY));
        messages.add(Message.of(question));
        return complete(messages).getContent();
    }

    /**
     * Starts a dialog in the given history: clears it and sets the system prompt.
     */
    public void startDialog(List<Message> history, String prompt) {
        history.clear();
        history.add(Message.ofSystem(prompt + ENGLISH_ONLY));
    }

    /**
     * Adds a user message to the dialog, asks the model and keeps its reply in the history.
     */
    public String continueDialog(List<Message> history, String question) {
        history.add(Message.of(question));
        Message reply = complete(history);
        history.add(reply);
        return reply.getContent();
    }

    /**
     * Sends prompt, message1, answer1, ..., messageN to the model and returns its reply.
     */
    protected Message complete(List<Message> messages) {
        ChatCompletion chatCompletion = ChatCompletion.builder()
                .model(model)
                .messages(messages)
                .maxTokens(1000)
                .temperature(0.9)
                .build();

        ChatCompletionResponse response = chatGPT.chatCompletion(chatCompletion);
        return response.getChoices().get(0).getMessage();
    }
}
