package com.unitsnnt.network;

import com.unitsnnt.quest.QuestDefinition;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Клиент -> сервер: кнопка «Сбор» у активного задания.
 */
public record CollectQuestPacket(String questId) {

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(this.questId, QuestDefinition.MAX_ID_LENGTH);
    }

    public static CollectQuestPacket decode(FriendlyByteBuf buffer) {
        return new CollectQuestPacket(buffer.readUtf(QuestDefinition.MAX_ID_LENGTH));
    }
}
