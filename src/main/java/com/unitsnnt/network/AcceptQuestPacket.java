package com.unitsnnt.network;

import com.unitsnnt.quest.QuestDefinition;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Клиент -> сервер: принять доступное задание.
 */
public record AcceptQuestPacket(String questId) {

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.questId, QuestDefinition.MAX_ID_LENGTH);
    }

    public static AcceptQuestPacket decode(FriendlyByteBuf buffer) {
        return new AcceptQuestPacket(buffer.readUtf(QuestDefinition.MAX_ID_LENGTH));
    }
}
