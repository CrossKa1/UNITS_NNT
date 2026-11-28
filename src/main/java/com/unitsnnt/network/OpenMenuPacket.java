package com.unitsnnt.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Сервер -> клиент: открыть главное меню (отправляется командой /quests).
 * Данные для меню уже лежат у клиента, поэтому пакет пустой.
 */
public record OpenMenuPacket() {

    public void encode(FriendlyByteBuf buffer) {
    }

    public static OpenMenuPacket decode(FriendlyByteBuf buffer) {
        return new OpenMenuPacket();
    }
}
