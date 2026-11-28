package com.unitsnnt.network;

import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRegistry;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер -> клиент: личные данные игрока — баланс, настройки, правило questqui, активные задания (с прогрессом по каждому
 * требуемому предмету; самое новое первым) и выполненные задания.
 */
public record PlayerDataPacket(long balance, List<ActiveEntry> active, List<String> completed,
                               boolean questsEnabled, boolean currencyHidden, boolean notificationsHidden,
                               boolean deactivated, List<String> chips) {

    /** Активное задание: id и сколько уже сдано по каждому требованию (в порядке требований). */
    public record ActiveEntry(String id, int[] progress) {
    }

    public PlayerDataPacket {
        active = List.copyOf(active);
        completed = List.copyOf(completed);
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeVarLong(this.balance);

        int activeSize = Math.min(this.active.size(), QuestRegistry.MAX_QUESTS);
        buffer.writeVarInt(activeSize);
        for (int index = 0; index < activeSize; index++) {
            ActiveEntry entry = this.active.get(index);
            buffer.writeUtf(entry.id(), QuestDefinition.MAX_ID_LENGTH);
            buffer.writeVarInt(entry.progress().length);
            for (int value : entry.progress()) {
                buffer.writeVarInt(value);
            }
        }

        int completedSize = Math.min(this.completed.size(), QuestRegistry.MAX_QUESTS);
        buffer.writeVarInt(completedSize);
        for (int index = 0; index < completedSize; index++) {
            buffer.writeUtf(this.completed.get(index), QuestDefinition.MAX_ID_LENGTH);
        }

        buffer.writeBoolean(this.questsEnabled);
        buffer.writeBoolean(this.currencyHidden);
        buffer.writeBoolean(this.notificationsHidden);
        buffer.writeBoolean(this.deactivated);
        for (int index = 0; index < 4; index++) {
            buffer.writeUtf(index < this.chips.size() ? this.chips.get(index) : "", 100);
        }
    }

    public static PlayerDataPacket decode(FriendlyByteBuf buffer) {
        long balance = buffer.readVarLong();

        int activeSize = Math.min(buffer.readVarInt(), QuestRegistry.MAX_QUESTS);
        List<ActiveEntry> active = new ArrayList<>(activeSize);
        for (int index = 0; index < activeSize; index++) {
            String id = buffer.readUtf(QuestDefinition.MAX_ID_LENGTH);
            int length = Math.min(buffer.readVarInt(), QuestDefinition.MAX_REQUIREMENTS);
            int[] progress = new int[length];
            for (int i = 0; i < length; i++) {
                progress[i] = buffer.readVarInt();
            }
            active.add(new ActiveEntry(id, progress));
        }

        int completedSize = Math.min(buffer.readVarInt(), QuestRegistry.MAX_QUESTS);
        List<String> completed = new ArrayList<>(completedSize);
        for (int index = 0; index < completedSize; index++) {
            completed.add(buffer.readUtf(QuestDefinition.MAX_ID_LENGTH));
        }
        boolean questsEnabled = buffer.readBoolean();
        boolean currencyHidden = buffer.readBoolean();
        boolean notificationsHidden = buffer.readBoolean();
        boolean deactivated = buffer.readBoolean();
        List<String> chips = new ArrayList<>(4);
        for (int index = 0; index < 4; index++) {
            chips.add(buffer.readUtf(100));
        }
        return new PlayerDataPacket(balance, active, completed, questsEnabled, currencyHidden, notificationsHidden,
                deactivated, chips);
    }
}
