package com.unitsnnt.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * Разбор legacy-цветов Minecraft ({@code §} и {@code &}) в полноценные
 * {@link Component} со стилями.
 *
 * <p>Такой подход не зависит от того, как ванильный рендерер обрабатывает
 * символ {@code §} внутри литерала, и гарантированно работает с кириллицей.</p>
 */
public final class QuestHudText {

    private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRr";

    private QuestHudText() {
    }

    public static Component parse(String input) {
        if (input == null || input.isEmpty()) {
            return Component.empty();
        }

        MutableComponent result = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder buffer = new StringBuilder();

        int index = 0;
        while (index < input.length()) {
            char current = input.charAt(index);
            boolean isCodeStart = (current == '§' || current == '&')
                    && index + 1 < input.length()
                    && COLOR_CODES.indexOf(input.charAt(index + 1)) >= 0;

            if (isCodeStart) {
                if (buffer.length() > 0) {
                    result.append(Component.literal(buffer.toString()).withStyle(style));
                    buffer.setLength(0);
                }
                ChatFormatting formatting = ChatFormatting.getByCode(input.charAt(index + 1));
                if (formatting != null) {
                    style = formatting.isFormat()
                            ? style.applyLegacyFormat(formatting)
                            : Style.EMPTY.applyLegacyFormat(formatting);
                }
                index += 2;
                continue;
            }

            buffer.append(current);
            index++;
        }

        if (buffer.length() > 0) {
            result.append(Component.literal(buffer.toString()).withStyle(style));
        }

        return result;
    }
}
