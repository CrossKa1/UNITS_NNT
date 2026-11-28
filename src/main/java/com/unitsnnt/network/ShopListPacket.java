package com.unitsnnt.network;

import com.unitsnnt.shop.ShopListing;
import com.unitsnnt.shop.ShopRegistry;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер -> клиент: ассортимент магазина. Отправляется при входе и когда он меняется.
 */
public record ShopListPacket(List<ShopListing> listings) {

    public ShopListPacket {
        listings = List.copyOf(listings);
    }

    public void encode(FriendlyByteBuf buffer) {
        int size = Math.min(this.listings.size(), ShopRegistry.MAX_LISTINGS);
        buffer.writeVarInt(size);
        for (int index = 0; index < size; index++) {
            ShopListing listing = this.listings.get(index);
            buffer.writeVarLong(listing.id());
            buffer.writeItem(listing.stack());
            buffer.writeVarLong(listing.price());
            buffer.writeUtf(listing.description(), ShopListing.MAX_DESCRIPTION_LENGTH);
        }
    }

    public static ShopListPacket decode(FriendlyByteBuf buffer) {
        int size = Math.min(buffer.readVarInt(), ShopRegistry.MAX_LISTINGS);
        List<ShopListing> listings = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            long id = buffer.readVarLong();
            var stack = buffer.readItem();
            long price = buffer.readVarLong();
            String description = buffer.readUtf(ShopListing.MAX_DESCRIPTION_LENGTH);
            listings.add(new ShopListing(id, stack, price, description));
        }
        return new ShopListPacket(listings);
    }
}
