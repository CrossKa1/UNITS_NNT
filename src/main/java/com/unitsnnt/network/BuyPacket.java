package com.unitsnnt.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Клиент -> сервер: купить {@code quantity} штук товара {@code listingId}.
 */
public record BuyPacket(long listingId, int quantity) {

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarLong(this.listingId);
        buffer.writeVarInt(this.quantity);
    }

    public static BuyPacket decode(FriendlyByteBuf buffer) {
        return new BuyPacket(buffer.readVarLong(), buffer.readVarInt());
    }
}
