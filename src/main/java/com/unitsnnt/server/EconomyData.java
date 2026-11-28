package com.unitsnnt.server;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Серверное хранилище данных всех игроков (по UUID) в данных мира.
 *
 * <p>Живёт в памяти и пишется на диск вместе с сохранением мира, поэтому частые операции
 * (сдача предметов, переводы) не создают нагрузки на диск. Перевод возможен и офлайн-игроку.</p>
 */
public final class EconomyData extends SavedData {

    private static final String NAME = "quest_hud_economy";
    private static final String PLAYERS = "Players";
    private static final String ID = "Id";

    private static final String JOIN_COUNTER = "JoinCounter";

    private final Map<UUID, PlayerQuestData> players = new HashMap<>();
    private long joinCounter;

    public static EconomyData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(EconomyData::load, EconomyData::new, NAME);
    }

    public static EconomyData load(CompoundTag tag) {
        EconomyData data = new EconomyData();
        data.joinCounter = tag.getLong(JOIN_COUNTER);
        ListTag list = tag.getList(PLAYERS, Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag entry = list.getCompound(index);
            if (entry.hasUUID(ID)) {
                data.players.put(entry.getUUID(ID), PlayerQuestData.fromTag(entry));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, PlayerQuestData> entry : this.players.entrySet()) {
            CompoundTag item = entry.getValue().toTag();
            item.putUUID(ID, entry.getKey());
            list.add(item);
        }
        tag.put(PLAYERS, list);
        tag.putLong(JOIN_COUNTER, this.joinCounter);
        return tag;
    }

    /** Данные игрока без создания записи; {@code null}, если игрока нет. */
    public PlayerQuestData peek(UUID id) {
        return this.players.get(id);
    }

    public Collection<Map.Entry<UUID, PlayerQuestData>> entries() {
        return this.players.entrySet();
    }

    public void remove(UUID id) {
        this.players.remove(id);
    }

    public long nextJoinOrder() {
        return ++this.joinCounter;
    }

    /** Поиск по последнему известному нику (без учёта регистра). */
    public UUID findByName(String name) {
        String wanted = name.toLowerCase(Locale.ROOT);
        for (Map.Entry<UUID, PlayerQuestData> entry : this.players.entrySet()) {
            if (entry.getValue().name.toLowerCase(Locale.ROOT).equals(wanted)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /** Данные игрока; создаются при первом обращении. */
    public PlayerQuestData of(UUID id) {
        return this.players.computeIfAbsent(id, key -> new PlayerQuestData());
    }
}
