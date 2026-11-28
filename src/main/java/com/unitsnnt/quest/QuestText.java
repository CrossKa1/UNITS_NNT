package com.unitsnnt.quest;

import java.util.regex.Pattern;

/**
 * Мелкие текстовые утилиты, общие для клиента и сервера.
 */
public final class QuestText {

    private static final Pattern COLOR_CODES = Pattern.compile("[§&][0-9A-FK-ORa-fk-or]");

    private QuestText() {
    }

    /** Убирает цветовые коды ({@code &a}, {@code §l} и т.п.) для сообщений в чат/статус. */
    public static String strip(String value) {
        return value == null ? "" : COLOR_CODES.matcher(value).replaceAll("");
    }

    public static String clamp(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
