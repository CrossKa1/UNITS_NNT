package com.unitsnnt.network;

import com.unitsnnt.shop.ShopListing;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/**
 * Клиент -> сервер (только креатив): выставить предмет в магазин.
 */
public record PublishShopItemPacket(ItemStack stack, long price, String description) {

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeItem(this.stack);
        buffer.writeVarLong(this.price);
        String text = this.description.length() <= ShopListing.MAX_DESCRIPTION_LENGTH
                ? this.description : this.description.substring(0, ShopListing.MAX_DESCRIPTION_LENGTH);
        buffer.writeUtf(text, ShopListing.MAX_DESCRIPTION_LENGTH);
    }

    public static PublishShopItemPacket decode(FriendlyByteBuf buffer) {
        return new PublishShopItemPacket(buffer.readItem(), buffer.readVarLong(),
                buffer.readUtf(ShopListing.MAX_DESCRIPTION_LENGTH));
    }
}
