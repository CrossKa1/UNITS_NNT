package com.unitsnnt.client;

import com.unitsnnt.leaders.LeaderEntry;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.PlayerDataPacket;
import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.shop.ShopListing;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Клиентский кэш: определения заданий и личные данные игрока. Только отображение —
 * истина всегда на сервере. Используется из главного потока клиента.
 */
public final class ClientData {

    public enum Status {
        AVAILABLE,
        ACTIVE,
        COMPLETED
    }

    private static final long MESSAGE_LIFETIME_MILLIS = 5000L;

    private static final Map<String, QuestDefinition> definitions = new LinkedHashMap<>();
    private static List<PlayerDataPacket.ActiveEntry> active = List.of();
    private static final Map<String, int[]> activeProgress = new HashMap<>();
    private static final Set<String> completed = new HashSet<>();
    private static long balance;
    private static boolean questsEnabled = true;
    private static boolean currencyHidden;
    private static boolean notificationsHidden;
    private static boolean deactivated;
    private static List<String> chips = List.of("", "", "", "");

    private static List<LeaderEntry> leaders = List.of();
    private static final Map<UUID, LeaderEntry> profiles = new HashMap<>();
    private static List<Packets.Summary> publications = List.of();
    private static final Map<Long, Packets.PublicationDetailPacket> details = new HashMap<>();
    private static List<ShopListing> shop = List.of();

    private static String message = "";
    private static boolean messageSuccess;
    private static long messageTimeMillis;

    private ClientData() {
    }

    public static void applyDefinitions(List<QuestDefinition> quests) {
        definitions.clear();
        for (QuestDefinition quest : quests) {
            definitions.put(quest.id(), quest);
        }
    }

    public static void applyShop(List<ShopListing> listings) {
        shop = listings;
    }

    public static void applyPlayerData(PlayerDataPacket packet) {
        balance = packet.balance();
        questsEnabled = packet.questsEnabled();
        currencyHidden = packet.currencyHidden();
        notificationsHidden = packet.notificationsHidden();
        deactivated = packet.deactivated();
        chips = packet.chips();
        active = packet.active();
        activeProgress.clear();
        for (PlayerDataPacket.ActiveEntry entry : active) {
            activeProgress.put(entry.id(), entry.progress());
        }
        completed.clear();
        completed.addAll(packet.completed());
    }

    public static void applyLeaders(List<LeaderEntry> entries) {
        leaders = entries;
        for (LeaderEntry entry : entries) {
            profiles.put(entry.id(), entry);
        }
    }

    public static void applyProfile(LeaderEntry entry) {
        profiles.put(entry.id(), entry);
    }

    public static void applyPublications(List<Packets.Summary> items) {
        publications = items;
    }

    public static void applyDetail(Packets.PublicationDetailPacket packet) {
        details.put(packet.id(), packet);
    }

    public static void showMessage(String text, boolean success) {
        message = text;
        messageSuccess = success;
        messageTimeMillis = System.currentTimeMillis();
    }

    public static void reset() {
        definitions.clear();
        active = List.of();
        activeProgress.clear();
        completed.clear();
        balance = 0L;
        shop = List.of();
        questsEnabled = true;
        currencyHidden = false;
        notificationsHidden = false;
        deactivated = false;
        chips = List.of("", "", "", "");
        leaders = List.of();
        profiles.clear();
        publications = List.of();
        details.clear();
        message = "";
    }

    public static Collection<QuestDefinition> definitions() {
        return definitions.values();
    }

    public static QuestDefinition definition(String id) {
        return definitions.get(id);
    }

    /** Активные задания, самое новое первым. */
    public static List<PlayerDataPacket.ActiveEntry> active() {
        return active;
    }

    public static int[] progress(String id) {
        return activeProgress.get(id);
    }

    public static List<ShopListing> shop() {
        return shop;
    }

    public static ShopListing shopListing(long id) {
        for (ShopListing listing : shop) {
            if (listing.id() == id) {
                return listing;
            }
        }
        return null;
    }

    public static List<LeaderEntry> leaders() {
        return leaders;
    }

    public static LeaderEntry profile(UUID id) {
        return profiles.get(id);
    }

    public static List<Packets.Summary> publications() {
        return publications;
    }

    public static Packets.Summary publication(long id) {
        for (Packets.Summary item : publications) {
            if (item.id() == id) {
                return item;
            }
        }
        return null;
    }

    public static Packets.PublicationDetailPacket detail(long id) {
        return details.get(id);
    }

    public static boolean currencyHidden() {
        return currencyHidden;
    }

    /** Профиль деактивирован: вход в хаб закрыт. */
    public static boolean deactivated() {
        return deactivated;
    }

    /** Чипы в слотах (id предмета или пустая строка). */
    public static List<String> chips() {
        return chips;
    }

    public static boolean notificationsHidden() {
        return notificationsHidden;
    }

    /** Значение правила questqui на сервере. */
    public static boolean questsEnabled() {
        return questsEnabled;
    }

    /** Вкладка «Квесты» доступна: правило questqui включено либо игрок OP/в креативе. */
    public static boolean questsVisible() {
        return questsEnabled || GuiUtil.isAdmin();
    }

    public static long balance() {
        return balance;
    }

    public static Status status(String id) {
        if (completed.contains(id)) {
            return Status.COMPLETED;
        }
        if (activeProgress.containsKey(id)) {
            return Status.ACTIVE;
        }
        return Status.AVAILABLE;
    }

    /** Задание для HUD: самое новое из активных. */
    public static QuestDefinition tracked() {
        for (PlayerDataPacket.ActiveEntry entry : active) {
            QuestDefinition definition = definitions.get(entry.id());
            if (definition != null) {
                return definition;
            }
        }
        return null;
    }

    /** Свежее сообщение о результате действия или пустая строка, если оно уже устарело. */
    public static String currentMessage() {
        if (message.isEmpty() || System.currentTimeMillis() - messageTimeMillis > MESSAGE_LIFETIME_MILLIS) {
            return "";
        }
        return message;
    }

    public static boolean currentMessageSuccess() {
        return messageSuccess;
    }
}
