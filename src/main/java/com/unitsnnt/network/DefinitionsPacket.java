package com.unitsnnt.network;

import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRegistry;
import com.unitsnnt.quest.QuestRequirement;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер -> клиент: список определений заданий.
 * Отправляется при входе и только когда администратор меняет задания, а не при каждом открытии GUI.
 */
public record DefinitionsPacket(List<QuestDefinition> quests) {

    public DefinitionsPacket {
        quests = List.copyOf(quests);
    }

    public void encode(FriendlyByteBuf buffer) {
        int size = Math.min(this.quests.size(), QuestRegistry.MAX_QUESTS);
        buffer.writeVarInt(size);
        for (int index = 0; index < size; index++) {
            QuestDefinition quest = this.quests.get(index);
            buffer.writeUtf(quest.id(), QuestDefinition.MAX_ID_LENGTH);
            buffer.writeUtf(quest.title(), QuestDefinition.MAX_TITLE_LENGTH);
            buffer.writeUtf(quest.description(), QuestDefinition.MAX_DESCRIPTION_LENGTH);
            buffer.writeUtf(quest.icon(), QuestDefinition.MAX_ICON_LENGTH);
            buffer.writeVarLong(quest.reward());
            buffer.writeVarInt(quest.requirements().size());
            for (QuestRequirement requirement : quest.requirements()) {
                buffer.writeUtf(requirement.item());
                buffer.writeVarInt(requirement.count());
            }
            buffer.writeBoolean(quest.main());
        }
    }

    public static DefinitionsPacket decode(FriendlyByteBuf buffer) {
        int size = Math.min(buffer.readVarInt(), QuestRegistry.MAX_QUESTS);
        List<QuestDefinition> quests = new ArrayList<>(size);
        for (int index = 0; index < size; index++) {
            String id = buffer.readUtf(QuestDefinition.MAX_ID_LENGTH);
            String title = buffer.readUtf(QuestDefinition.MAX_TITLE_LENGTH);
            String description = buffer.readUtf(QuestDefinition.MAX_DESCRIPTION_LENGTH);
            String icon = buffer.readUtf(QuestDefinition.MAX_ICON_LENGTH);
            long reward = buffer.readVarLong();
            int requirementCount = Math.min(buffer.readVarInt(), QuestDefinition.MAX_REQUIREMENTS);
            List<QuestRequirement> requirements = new ArrayList<>(requirementCount);
            for (int r = 0; r < requirementCount; r++) {
                String item = buffer.readUtf();
                int count = buffer.readVarInt();
                requirements.add(new QuestRequirement(item, count));
            }
            boolean main = buffer.readBoolean();
            quests.add(new QuestDefinition(id, title, description, icon, reward, requirements, List.of(), main));
        }
        return new DefinitionsPacket(quests);
    }
}
