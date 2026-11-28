package com.unitsnnt.network;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Клиент -> сервер (только креатив): создать задание. Предметы и список игроков приходят
 * текстом в стиле команд Minecraft, разбор и проверка выполняются на сервере.
 */
public record CreateQuestPacket(String title, String description, String itemsText, String icon,
                                String visibleToText, long reward, boolean main) {

    public static final int MAX_TITLE = 100;
    public static final int MAX_DESCRIPTION = 300;
    public static final int MAX_ITEMS_TEXT = 400;
    public static final int MAX_ICON = 100;
    public static final int MAX_VISIBLE_TEXT = 400;

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(cut(this.title, MAX_TITLE), MAX_TITLE);
        buffer.writeUtf(cut(this.description, MAX_DESCRIPTION), MAX_DESCRIPTION);
        buffer.writeUtf(cut(this.itemsText, MAX_ITEMS_TEXT), MAX_ITEMS_TEXT);
        buffer.writeUtf(cut(this.icon, MAX_ICON), MAX_ICON);
        buffer.writeUtf(cut(this.visibleToText, MAX_VISIBLE_TEXT), MAX_VISIBLE_TEXT);
        buffer.writeVarLong(this.reward);
        buffer.writeBoolean(this.main);
    }

    public static CreateQuestPacket decode(FriendlyByteBuf buffer) {
        return new CreateQuestPacket(
                buffer.readUtf(MAX_TITLE),
                buffer.readUtf(MAX_DESCRIPTION),
                buffer.readUtf(MAX_ITEMS_TEXT),
                buffer.readUtf(MAX_ICON),
                buffer.readUtf(MAX_VISIBLE_TEXT),
                buffer.readVarLong(),
                buffer.readBoolean());
    }

    private static String cut(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
