package com.unitsnnt.client;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/**
 * Клавиши мода (только клиент). Переназначаются в настройках управления.
 */
public final class QuestKeys {

    /** Открыть/закрыть главное меню. По умолчанию — J. */
    public static final KeyMapping OPEN_MENU = new KeyMapping(
            "key.units_nnt.menu",
            GLFW.GLFW_KEY_J,
            "key.categories.units_nnt"
    );

    private QuestKeys() {
    }
}
