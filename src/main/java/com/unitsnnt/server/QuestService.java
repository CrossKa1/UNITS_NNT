package com.unitsnnt.server;

import com.mojang.authlib.GameProfile;
import com.unitsnnt.network.DefinitionsPacket;
import com.unitsnnt.UnitsRules;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.PlayerDataPacket;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.network.ShopListPacket;
import com.unitsnnt.network.ResultPacket;
import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRegistry;
import com.unitsnnt.quest.QuestRequirement;
import com.unitsnnt.quest.QuestText;
import com.unitsnnt.shop.ShopRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Вся серверная логика: принятие и сдача заданий, награды, переводы, синхронизация.
 * Клиент ничего не решает сам — только присылает запросы, а здесь всё проверяется.
 */
public final class QuestService {

    /** Минимальный интервал между действиями одного игрока (защита от спама пакетами). */
    private static final int MIN_ACTION_INTERVAL_TICKS = 4;
    private static final Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private static final Map<UUID, Integer> LAST_ACTION_TICK = new HashMap<>();

    private QuestService() {
    }

    // ------------------------------------------------------------------ защита от спама

    public static boolean allowAction(ServerPlayer player) {
        int now = player.server.getTickCount();
        Integer last = LAST_ACTION_TICK.get(player.getUUID());
        if (last != null && now - last < MIN_ACTION_INTERVAL_TICKS) {
            return false;
        }
        LAST_ACTION_TICK.put(player.getUUID(), now);
        return true;
    }

    public static void forget(UUID playerId) {
        LAST_ACTION_TICK.remove(playerId);
    }

    public static void clearTransient() {
        LAST_ACTION_TICK.clear();
    }

    // ------------------------------------------------------------------ данные и синхронизация

    public static PlayerQuestData data(ServerPlayer player) {
        return EconomyData.get(player.server).of(player.getUUID());
    }

    public static void markDirty(ServerPlayer player) {
        EconomyData.get(player.server).setDirty();
        LeaderService.markDirty();
    }

    /** OP или креатив: могут менять настройки, создавать контент и видеть квесты при questqui=false. */
    public static boolean isAdmin(ServerPlayer player) {
        return player.isCreative() || player.hasPermissions(2);
    }

    public static boolean questRuleEnabled(MinecraftServer server) {
        return server.getGameRules().getBoolean(UnitsRules.QUESTQUI);
    }

    /** Хаб квестов доступен, если правило questqui включено либо игрок OP/в креативе. */
    public static boolean questsAllowed(ServerPlayer player) {
        return questRuleEnabled(player.server) || isAdmin(player);
    }

    /** Деактивированный профиль не может пользоваться хабом (админы не ограничиваются). */
    public static boolean hubBlocked(ServerPlayer player) {
        if (isAdmin(player)) {
            return false;
        }
        PlayerQuestData data = EconomyData.get(player.server).peek(player.getUUID());
        return data != null && data.deactivated;
    }

    /** Удаление квеста (OP или креатив). */
    public static void deleteQuest(Packets.DeleteQuestPacket packet, ServerPlayer player) {
        if (!isAdmin(player)) {
            fail(player, "Удалять квесты могут только OP и игроки в креативе.");
            return;
        }
        QuestDefinition quest = QuestRegistry.get(packet.id());
        if (quest == null) {
            fail(player, "Задание не найдено.");
            return;
        }
        QuestRegistry.remove(quest.id());
        onQuestsChanged(player.server);
        ok(player, "Квест удалён: " + QuestText.strip(quest.title()));
    }

    /** При размещении основного квеста игрокам, которые его видят, показывается всплывающее уведомление. */
    public static void announceMainQuest(MinecraftServer server, QuestDefinition quest) {
        String icon = quest.icon();
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            PlayerQuestData data = data(target);
            if (!data.notificationsHidden && quest.isVisibleTo(target.getGameProfile().getName())) {
                QuestNetwork.sendTo(target, new Packets.ToastPacket(icon, "Новый основной квест",
                        QuestText.strip(quest.title())));
            }
        }
    }

    /** Вызывается при смене правила questqui: клиентам нужно знать новое значение. */
    public static void onRuleChanged(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendData(player);
        }
    }

    /** Переключатель правила questqui из админ-панели. */
    public static void setQuestRule(Packets.QuestRulePacket packet, ServerPlayer player) {
        if (!isAdmin(player)) {
            fail(player, "Менять правило questqui могут только OP и игроки в креативе.");
            return;
        }
        player.server.getGameRules().getRule(UnitsRules.QUESTQUI).set(packet.enabled(), player.server);
        ok(player, "Правило questqui: " + (packet.enabled() ? "включено" : "выключено"));
    }

    /** Игроку отправляются только те задания, которые ему разрешено видеть. */
    public static void sendDefinitions(ServerPlayer player) {
        PlayerQuestData data = data(player);
        List<QuestDefinition> visible = new ArrayList<>();
        for (QuestDefinition quest : QuestRegistry.all()) {
            if (isVisible(player, data, quest)) {
                visible.add(quest);
            }
        }
        QuestNetwork.sendTo(player, new DefinitionsPacket(visible));
    }

    /** Задание видно, если оно открыто для игрока либо уже принято или выполнено им. */
    public static boolean isVisible(ServerPlayer player, PlayerQuestData data, QuestDefinition quest) {
        return quest.isVisibleTo(player.getGameProfile().getName())
                || data.active.containsKey(quest.id())
                || data.completed.contains(quest.id());
    }

    public static void sendShop(ServerPlayer player) {
        QuestNetwork.sendTo(player, new ShopListPacket(ShopRegistry.all()));
    }

    public static void onShopChanged(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendShop(player);
        }
    }

    public static void sendData(ServerPlayer player) {
        QuestNetwork.sendTo(player, buildDataPacket(player, data(player)));
    }

    /** Задания + магазин + данные игрока: при входе. */
    public static void syncAll(ServerPlayer player) {
        sendDefinitions(player);
        sendShop(player);
        sendData(player);
    }

    /** После правок заданий: магазин не меняется, поэтому его не пересылаем. */
    public static void onQuestsChanged(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendDefinitions(player);
            sendData(player);
        }
    }

    private static PlayerDataPacket buildDataPacket(ServerPlayer player, PlayerQuestData data) {
        List<PlayerDataPacket.ActiveEntry> active = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : data.active.entrySet()) {
            QuestDefinition quest = QuestRegistry.get(entry.getKey());
            if (quest == null) {
                continue;
            }
            active.add(new PlayerDataPacket.ActiveEntry(quest.id(), normalized(quest, entry.getValue())));
        }
        // Самое новое задание первым — именно его показывает HUD.
        Collections.reverse(active);

        List<String> completed = new ArrayList<>();
        for (String id : data.completed) {
            if (QuestRegistry.get(id) != null) {
                completed.add(id);
            }
        }
        return new PlayerDataPacket(data.balance, active, completed, questRuleEnabled(player.server),
                data.currencyHidden, data.notificationsHidden, data.deactivated, java.util.Arrays.asList(data.chips));
    }

    private static int[] normalized(QuestDefinition quest, int[] stored) {
        List<QuestRequirement> requirements = quest.requirements();
        int[] result = new int[requirements.size()];
        for (int index = 0; index < result.length; index++) {
            int value = index < stored.length ? stored[index] : 0;
            result[index] = Math.max(0, Math.min(value, requirements.get(index).count()));
        }
        return result;
    }

    // ------------------------------------------------------------------ действия игрока

    public static void accept(ServerPlayer player, String questId) {
        if (!questsAllowed(player)) {
            fail(player, "Хаб квестов сейчас недоступен.");
            return;
        }
        QuestDefinition quest = QuestRegistry.get(questId);
        PlayerQuestData data = data(player);
        if (quest == null || !isVisible(player, data, quest)) {
            fail(player, "Задание не найдено.");
            return;
        }
        if (data.completed.contains(quest.id())) {
            fail(player, "Это задание уже выполнено.");
            return;
        }
        if (data.active.containsKey(quest.id())) {
            fail(player, "Задание уже принято.");
            return;
        }

        data.active.put(quest.id(), new int[quest.requirements().size()]);
        markDirty(player);
        sendData(player);
        ok(player, "Задание принято: " + QuestText.strip(quest.title()));
    }

    /** Кнопка «Сбор»: забирает из инвентаря нужные предметы и засчитывает прогресс. */
    public static void collect(ServerPlayer player, String questId) {
        if (!questsAllowed(player)) {
            fail(player, "Хаб квестов сейчас недоступен.");
            return;
        }
        QuestDefinition quest = QuestRegistry.get(questId);
        if (quest == null) {
            fail(player, "Задание не найдено.");
            return;
        }
        PlayerQuestData data = data(player);
        int[] progress = data.progress(quest);
        if (progress == null) {
            fail(player, "Это задание не активно.");
            return;
        }

        boolean changed = false;
        List<QuestRequirement> requirements = quest.requirements();
        for (int index = 0; index < requirements.size(); index++) {
            QuestRequirement requirement = requirements.get(index);
            int remaining = requirement.count() - progress[index];
            if (remaining <= 0) {
                continue;
            }
            Item item = resolveItem(requirement.item());
            if (item == null) {
                continue;
            }
            int taken = takeItems(player, item, remaining);
            if (taken > 0) {
                progress[index] += taken;
                changed = true;
            }
        }

        boolean done = true;
        for (int index = 0; index < requirements.size(); index++) {
            if (progress[index] < requirements.get(index).count()) {
                done = false;
                break;
            }
        }

        if (!changed && !done) {
            fail(player, "В инвентаре нет нужных предметов.");
            return;
        }

        if (done) {
            data.active.remove(quest.id());
            data.completed.add(quest.id());
            data.addBalance(quest.reward());
            markDirty(player);
            sendData(player);
            ok(player, "Задание выполнено: " + QuestText.strip(quest.title())
                    + (quest.reward() > 0 ? ". Награда: " + quest.reward() : ""));
        } else {
            markDirty(player);
            sendData(player);
            ok(player, "Предметы сданы, прогресс обновлён.");
        }
    }

    public static void transfer(ServerPlayer from, String rawName, long amount) {
        String name = rawName == null ? "" : rawName.trim();
        if (!PLAYER_NAME.matcher(name).matches()) {
            fail(from, "Введите корректный никнейм.");
            return;
        }
        if (amount <= 0 || amount > PlayerQuestData.MAX_BALANCE) {
            fail(from, "Введите корректную сумму.");
            return;
        }

        MinecraftServer server = from.server;
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        UUID targetId;
        String targetName;
        if (online != null) {
            targetId = online.getUUID();
            targetName = online.getGameProfile().getName();
        } else {
            GameProfileCache cache = server.getProfileCache();
            Optional<GameProfile> profile = cache == null ? Optional.empty() : cache.get(name);
            if (profile.isEmpty()) {
                fail(from, "Игрок «" + name + "» не найден.");
                return;
            }
            targetId = profile.get().getId();
            targetName = profile.get().getName();
        }

        if (targetId.equals(from.getUUID())) {
            fail(from, "Нельзя переводить валюту самому себе.");
            return;
        }

        EconomyData economy = EconomyData.get(server);
        PlayerQuestData sender = economy.of(from.getUUID());
        PlayerQuestData receiver = economy.of(targetId);
        if (sender.deactivated) {
            fail(from, "Ваш профиль деактивирован: переводы запрещены.");
            return;
        }
        if (receiver.deactivated) {
            fail(from, "Профиль получателя деактивирован: переводы ему запрещены.");
            return;
        }
        if (sender.balance < amount) {
            fail(from, "Недостаточно средств.");
            return;
        }
        if (receiver.balance + amount > PlayerQuestData.MAX_BALANCE) {
            fail(from, "У получателя переполнится баланс.");
            return;
        }

        sender.balance -= amount;
        receiver.balance += amount;
        economy.setDirty();
        LeaderService.markDirty();

        sendData(from);
        ok(from, "Переведено " + amount + " игроку " + targetName + ".");
        if (online != null) {
            sendData(online);
            ok(online, "Вам перевели " + amount + " от " + from.getGameProfile().getName() + ".");
        }
    }

    // ------------------------------------------------------------------ админские операции

    /** Выдаёт задание игроку: делает его активным с нуля, даже если оно уже было выполнено. */
    public static void give(ServerPlayer player, QuestDefinition quest) {
        PlayerQuestData data = data(player);
        data.completed.remove(quest.id());
        data.active.remove(quest.id());
        data.active.put(quest.id(), new int[quest.requirements().size()]);
        markDirty(player);
        sendData(player);
        ok(player, "Вам выдано задание: " + QuestText.strip(quest.title()));

    }

    /** Сбрасывает задание: оно снова становится просто доступным. */
    public static void reset(ServerPlayer player, QuestDefinition quest) {
        PlayerQuestData data = data(player);
        data.active.remove(quest.id());
        data.completed.remove(quest.id());
        markDirty(player);
        sendData(player);
    }

    public static void setBalance(ServerPlayer player, long amount) {
        PlayerQuestData data = data(player);
        data.balance = 0L;
        data.addBalance(amount);
        markDirty(player);
        sendData(player);
    }

    public static void addBalance(ServerPlayer player, long delta) {
        data(player).addBalance(delta);
        markDirty(player);
        sendData(player);
    }

    // ------------------------------------------------------------------ вспомогательное

    private static Item resolveItem(String id) {
        ResourceLocation location = ResourceLocation.tryParse(id);
        if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
            return null;
        }
        return ForgeRegistries.ITEMS.getValue(location);
    }

    /** Забирает до {@code amount} предметов из основного инвентаря (не из брони). */
    private static int takeItems(ServerPlayer player, Item item, int amount) {
        Inventory inventory = player.getInventory();
        int remaining = amount;
        for (int slot = 0; slot < inventory.items.size() && remaining > 0; slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (stack.isEmpty() || !stack.is(item)) {
                continue;
            }
            int taken = Math.min(remaining, stack.getCount());
            stack.shrink(taken);
            if (stack.isEmpty()) {
                inventory.items.set(slot, ItemStack.EMPTY);
            }
            remaining -= taken;
        }
        if (remaining != amount) {
            inventory.setChanged();
        }
        return amount - remaining;
    }

    public static void ok(ServerPlayer player, String message) {
        QuestNetwork.sendTo(player, new ResultPacket(message, true));
    }

    public static void fail(ServerPlayer player, String message) {
        QuestNetwork.sendTo(player, new ResultPacket(message, false));
    }
}
