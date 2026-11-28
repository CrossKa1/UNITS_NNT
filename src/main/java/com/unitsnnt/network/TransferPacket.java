package com.unitsnnt.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Клиент -> сервер: перевод валюты другому игроку (никнейм и сумма).
 */
public record TransferPacket(String targetName, long amount) {

    public static final int MAX_NAME_LENGTH = 16;

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.targetName, MAX_NAME_LENGTH);
        buffer.writeVarLong(this.amount);
    }

    public static TransferPacket decode(FriendlyByteBuf buffer) {
        return new TransferPacket(buffer.readUtf(MAX_NAME_LENGTH), buffer.readVarLong());
    }
}
