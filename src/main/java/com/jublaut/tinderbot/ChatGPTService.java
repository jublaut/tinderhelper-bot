package com.jublaut.tinderbot;

import com.plexpt.chatgpt.ChatGPT;
import com.plexpt.chatgpt.entity.chat.ChatCompletion;
import com.plexpt.chatgpt.entity.chat.ChatCompletionResponse;
import com.plexpt.chatgpt.entity.chat.Message;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ChatGPTService {
    private static final String DEFAULT_MODEL = "gpt-4o-mini";

    /** Appended to every system prompt so the model always answers in English. */
    private static final String ENGLISH_ONLY =
            "\n\nAlways reply in English, even if the user writes in another language.";

    private final ChatGPT chatGPT;
    private final String model;

    private List<Message> messageHistory = new ArrayList<>(); // conversation history, needed for dialogs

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

    /**
     * One-off request: a system prompt (context) plus a single question.
     * Previous history is dropped.
     */
    public String sendMessage(String prompt, String question) {
        Message system = Message.ofSystem(prompt + ENGLISH_ONLY);
        Message message = Message.of(question);
        messageHistory = new ArrayList<>(Arrays.asList(system, message));

        return sendMessagesToChatGPT();
    }

    /**
     * Starts a dialog: sets the system prompt and clears the history.
     */
    public void setPrompt(String prompt) {
        Message system = Message.ofSystem(prompt + ENGLISH_ONLY);
        messageHistory = new ArrayList<>(List.of(system));
    }

    /**
     * Adds a user message to the current dialog and returns the model's reply.
     */
    public String addMessage(String question) {
        Message message = Message.of(question);
        messageHistory.add(message);

        return sendMessagesToChatGPT();
    }

    /**
     * Sends prompt, message1, answer1, ..., messageN to the model.
     * The reply is appended to messageHistory so the dialog can continue.
     */
    private String sendMessagesToChatGPT() {
        ChatCompletion chatCompletion = ChatCompletion.builder()
                .model(model)
                .messages(messageHistory)
                .maxTokens(1000)
                .temperature(0.9)
                .build();

        ChatCompletionResponse response = chatGPT.chatCompletion(chatCompletion);
        Message res = response.getChoices().get(0).getMessage();
        messageHistory.add(res);

        return res.getContent();
    }
}
