package com.unitsnnt.server;

import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRequirement;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Данные одного игрока на сервере: баланс, активные задания с прогрессом и выполненные.
 */
public final class PlayerQuestData {

    public static final long MAX_BALANCE = 1_000_000_000_000L;

    private static final String BALANCE = "Balance";
    private static final String ACTIVE = "Active";
    private static final String QUEST = "Quest";
    private static final String PROGRESS = "Progress";
    private static final String COMPLETED = "Completed";
    private static final String NAME = "Name";
    private static final String DEATHS = "Deaths";
    private static final String REPUTATION = "Rep";
    private static final String NAIV = "Naiv";
    private static final String JOB = "Job";
    private static final String DEACTIVATED = "Deactivated";
    private static final String HIDDEN = "Hidden";
    private static final String CREATED = "Created";
    private static final String FROZEN = "Frozen";
    private static final String CURRENCY_HIDDEN = "CurHidden";
    private static final String NOTIFICATIONS_HIDDEN = "NotifHidden";
    private static final String JOIN_ORDER = "Join";
    private static final String CHIPS = "Chips";

    public static final int CHIP_SLOTS = 4;

    public static final int DEFAULT_REPUTATION = 50;
    public static final int MAX_REPUTATION = 1000;

    public long balance;

    // --- профиль для вкладки «Лидеры» ---
    public String name = "";
    public int deaths;
    public int reputation = DEFAULT_REPUTATION;
    public String naiv = "";
    public int job;
    public boolean deactivated;
    public boolean hidden;
    /** Есть ли профиль в лидерборде (создаётся при входе или вручную). */
    public boolean created;
    /** Место, которое игрок занимал в момент деактивации. */
    public int frozenRank;
    public long joinOrder;

    /** Чипы в слотах («Улучшения»): id предмета или пустая строка. */
    public final String[] chips = {"", "", "", ""};

    // --- настройки игрока ---
    public boolean currencyHidden;
    public boolean notificationsHidden;

    /** Порядок вставки = порядок принятия заданий. Значение — сдано по каждому требованию. */
    public final LinkedHashMap<String, int[]> active = new LinkedHashMap<>();
    public final LinkedHashSet<String> completed = new LinkedHashSet<>();

    /**
     * Прогресс активного задания, подогнанный под актуальный список требований
     * (администратор мог изменить задание, пока оно было активно).
     *
     * @return {@code null}, если задание не активно
     */
    public int[] progress(QuestDefinition quest) {
        int[] stored = this.active.get(quest.id());
        if (stored == null) {
            return null;
        }
        List<QuestRequirement> requirements = quest.requirements();
        if (stored.length != requirements.size()) {
            stored = Arrays.copyOf(stored, requirements.size());
            this.active.put(quest.id(), stored);
        }
        for (int index = 0; index < stored.length; index++) {
            stored[index] = Math.max(0, Math.min(stored[index], requirements.get(index).count()));
        }
        return stored;
    }

    /** Меняет баланс, не выходя за [0; MAX_BALANCE]. */
    public void addBalance(long delta) {
        this.balance = Math.max(0L, Math.min(MAX_BALANCE, this.balance + delta));
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putLong(BALANCE, this.balance);

        ListTag activeList = new ListTag();
        for (var entry : this.active.entrySet()) {
            CompoundTag item = new CompoundTag();
            item.putString(QUEST, entry.getKey());
            item.putIntArray(PROGRESS, entry.getValue());
            activeList.add(item);
        }
        tag.put(ACTIVE, activeList);

        ListTag completedList = new ListTag();
        for (String id : this.completed) {
            completedList.add(StringTag.valueOf(id));
        }
        tag.put(COMPLETED, completedList);

        tag.putString(NAME, this.name);
        tag.putInt(DEATHS, this.deaths);
        tag.putInt(REPUTATION, this.reputation);
        tag.putString(NAIV, this.naiv);
        tag.putInt(JOB, this.job);
        tag.putBoolean(DEACTIVATED, this.deactivated);
        tag.putBoolean(HIDDEN, this.hidden);
        tag.putBoolean(CREATED, this.created);
        tag.putInt(FROZEN, this.frozenRank);
        tag.putLong(JOIN_ORDER, this.joinOrder);
        tag.putBoolean(CURRENCY_HIDDEN, this.currencyHidden);
        tag.putBoolean(NOTIFICATIONS_HIDDEN, this.notificationsHidden);
        ListTag chipList = new ListTag();
        for (String chip : this.chips) {
            chipList.add(StringTag.valueOf(chip));
        }
        tag.put(CHIPS, chipList);
        return tag;
    }

    public static PlayerQuestData fromTag(CompoundTag tag) {
        PlayerQuestData data = new PlayerQuestData();
        data.balance = Math.max(0L, Math.min(MAX_BALANCE, tag.getLong(BALANCE)));

        ListTag activeList = tag.getList(ACTIVE, Tag.TAG_COMPOUND);
        for (int index = 0; index < activeList.size(); index++) {
            CompoundTag item = activeList.getCompound(index);
            data.active.put(item.getString(QUEST), item.getIntArray(PROGRESS));
        }

        ListTag completedList = tag.getList(COMPLETED, Tag.TAG_STRING);
        for (int index = 0; index < completedList.size(); index++) {
            data.completed.add(completedList.getString(index));
        }

        data.name = tag.getString(NAME);
        data.deaths = Math.max(0, tag.getInt(DEATHS));
        data.reputation = tag.contains(REPUTATION)
                ? Math.max(0, Math.min(MAX_REPUTATION, tag.getInt(REPUTATION))) : DEFAULT_REPUTATION;
        data.naiv = tag.getString(NAIV);
        data.job = Math.max(0, tag.getInt(JOB));
        data.deactivated = tag.getBoolean(DEACTIVATED);
        data.hidden = tag.getBoolean(HIDDEN);
        // Старые сохранения без этого поля: игрок уже играл, профиль у него есть.
        data.created = !tag.contains(CREATED) || tag.getBoolean(CREATED);
        data.frozenRank = tag.getInt(FROZEN);
        data.joinOrder = tag.getLong(JOIN_ORDER);
        data.currencyHidden = tag.getBoolean(CURRENCY_HIDDEN);
        data.notificationsHidden = tag.getBoolean(NOTIFICATIONS_HIDDEN);
        ListTag chipList = tag.getList(CHIPS, Tag.TAG_STRING);
        for (int index = 0; index < CHIP_SLOTS && index < chipList.size(); index++) {
            data.chips[index] = chipList.getString(index);
        }
        return data;
    }
}
