package com.jublaut.tinderbot;

import com.plexpt.chatgpt.entity.chat.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the bot remembers about one Telegram user.
 * Each user gets their own session, so two people using the bot at the same time
 * never see each other's mode, answers or chat history.
 */
public class UserSession {
    DialogMode mode = DialogMode.MAIN;
    List<String> chat = new ArrayList<>();          // pasted conversation for /message
    UserInfo myInfo;                                // /profile answers
    UserInfo partnerInfo;                           // /opener answers
    int questionNumber;
    final List<Message> gptHistory = new ArrayList<>(); // ongoing /date dialog with the model
}
