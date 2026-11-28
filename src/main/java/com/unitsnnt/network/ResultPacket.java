package com.unitsnnt.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Сервер -> клиент: короткий результат действия игрока (принял, сдал, перевёл, ошибка).
 */
public record ResultPacket(String message, boolean success) {

    private static final int MAX_LENGTH = 256;

    public void encode(FriendlyByteBuf buffer) {
        String text = this.message.length() <= MAX_LENGTH ? this.message : this.message.substring(0, MAX_LENGTH);
        buffer.writeUtf(text, MAX_LENGTH);
        buffer.writeBoolean(this.success);
    }

    public static ResultPacket decode(FriendlyByteBuf buffer) {
        return new ResultPacket(buffer.readUtf(MAX_LENGTH), buffer.readBoolean());
    }
}
