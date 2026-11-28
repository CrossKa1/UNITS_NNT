package com.unitsnnt.server;

import com.mojang.authlib.GameProfile;
import com.unitsnnt.leaders.LeaderEntry;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Лидерборд и профили: рейтинг по валюте, статусы, репутация, НАИВ, должности и настройки игрока.
 *
 * <p>Лидерборд рассылается не чаще раза в 2 секунды и только если что-то изменилось, поэтому
 * частые изменения баланса не нагружают сервер и сеть.</p>
 */
public final class LeaderService {

    private static final int BROADCAST_INTERVAL_TICKS = 40;
    private static final int ACTION_CREATE = 0;
    private static final int ACTION_DELETE = 1;
    private static final int ACTION_DEACTIVATE = 2;
    private static final int ACTION_ACTIVATE = 3;
    private static final int ACTION_HIDE = 4;
    private static final int ACTION_SHOW = 5;

    private static boolean dirty;
    private static int ticksSinceBroadcast;

    private record Ranked(UUID id, PlayerQuestData data, int rank) {
    }

    private record Target(UUID id, String name) {
    }

    private LeaderService() {
    }

    // ------------------------------------------------------------------ рассылка

    public static void markDirty() {
        dirty = true;
    }

    public static void onServerTick(MinecraftServer server) {
        ticksSinceBroadcast++;
        if (dirty && ticksSinceBroadcast >= BROADCAST_INTERVAL_TICKS) {
            dirty = false;
            ticksSinceBroadcast = 0;
            List<Ranked> ranked = rank(server);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                sendLeaders(player, ranked);
            }
        }
    }

    public static void sendLeaders(ServerPlayer player) {
        sendLeaders(player, rank(player.server));
    }

    private static void sendLeaders(ServerPlayer viewer, List<Ranked> ranked) {
        List<LeaderEntry> entries = new ArrayList<>(ranked.size());
        for (Ranked item : ranked) {
            entries.add(entryOf(viewer.server, item.id(), item.data(), item.rank(), viewer.getUUID()));
        }
        QuestNetwork.sendTo(viewer, new Packets.LeadersPacket(entries));
    }

    /** Активные по убыванию валюты, затем деактивированные (место у них замороженное). Скрытые не входят. */
    private static List<Ranked> rank(MinecraftServer server) {
        List<Map.Entry<UUID, PlayerQuestData>> active = new ArrayList<>();
        List<Map.Entry<UUID, PlayerQuestData>> deactivated = new ArrayList<>();
        for (Map.Entry<UUID, PlayerQuestData> entry : EconomyData.get(server).entries()) {
            PlayerQuestData data = entry.getValue();
            if (!data.created || data.hidden) {
                continue;
            }
            (data.deactivated ? deactivated : active).add(entry);
        }
        // При равной валюте порядок стабильный: кто раньше создал профиль, тот выше.
        active.sort(Comparator.<Map.Entry<UUID, PlayerQuestData>>comparingLong(e -> -e.getValue().balance)
                .thenComparingLong(e -> e.getValue().joinOrder));
        deactivated.sort(Comparator.<Map.Entry<UUID, PlayerQuestData>>comparingInt(e -> e.getValue().frozenRank)
                .thenComparingLong(e -> e.getValue().joinOrder));

        List<Ranked> result = new ArrayList<>(active.size() + deactivated.size());
        int rank = 1;
        for (Map.Entry<UUID, PlayerQuestData> entry : active) {
            result.add(new Ranked(entry.getKey(), entry.getValue(), rank++));
        }
        for (Map.Entry<UUID, PlayerQuestData> entry : deactivated) {
            result.add(new Ranked(entry.getKey(), entry.getValue(), Math.max(1, entry.getValue().frozenRank)));
        }
        return result;
    }

    private static LeaderEntry entryOf(MinecraftServer server, UUID id, PlayerQuestData data, int rank, UUID viewer) {
        boolean online = server.getPlayerList().getPlayer(id) != null;
        long balance = data.currencyHidden && !id.equals(viewer) ? -1L : data.balance;
        int status = (data.deactivated ? LeaderEntry.STATUS_DEACTIVATED : 0) | (data.hidden ? LeaderEntry.STATUS_HIDDEN : 0);
        String name = data.name.isEmpty() ? id.toString().substring(0, 8) : data.name;
        return new LeaderEntry(id, name, rank, balance, online, status, data.deaths, data.completed.size(),
                data.reputation, data.naiv, data.job);
    }

    // ------------------------------------------------------------------ профиль

    /** Создаёт профиль при входе игрока и обновляет ник. */
    public static void ensureProfile(ServerPlayer player) {
        EconomyData economy = EconomyData.get(player.server);
        PlayerQuestData data = economy.of(player.getUUID());
        data.name = player.getGameProfile().getName();
        if (!data.created) {
            data.created = true;
            data.hidden = false;
        }
        if (data.joinOrder == 0L) {
            data.joinOrder = economy.nextJoinOrder();
        }
        economy.setDirty();
        markDirty();
    }

    public static void onPlayerDeath(ServerPlayer player) {
        PlayerQuestData data = QuestService.data(player);
        data.deaths++;
        QuestService.markDirty(player);
    }

    /** Запрос профиля (клик по игроку, клик по нику в комментарии). */
    public static void sendProfile(Packets.ProfileRequestPacket packet, ServerPlayer viewer) {
        sendProfileTo(viewer, packet.id());
    }

    private static void sendProfileTo(ServerPlayer viewer, UUID id) {
        MinecraftServer server = viewer.server;
        PlayerQuestData data = EconomyData.get(server).peek(id);
        LeaderEntry entry;
        if (data == null) {
            entry = new LeaderEntry(id, knownName(server, id), 0, 0L, server.getPlayerList().getPlayer(id) != null,
                    0, 0, 0, PlayerQuestData.DEFAULT_REPUTATION, "", 0);
        } else {
            int rank = 0;
            for (Ranked item : rank(server)) {
                if (item.id().equals(id)) {
                    rank = item.rank();
                    break;
                }
            }
            entry = entryOf(server, id, data, rank, viewer.getUUID());
        }
        QuestNetwork.sendTo(viewer, new Packets.ProfilePacket(entry));
    }

    private static String knownName(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache != null) {
            Optional<GameProfile> profile = cache.get(id);
            if (profile.isPresent()) {
                return profile.get().getName();
            }
        }
        return id.toString().substring(0, 8);
    }

    /** Правка репутации, НАИВ или должности (OP или креатив). */
    public static void edit(Packets.ProfileEditPacket packet, ServerPlayer actor) {
        if (!QuestService.isAdmin(actor)) {
            QuestService.fail(actor, "Менять профили могут только OP и игроки в креативе.");
            return;
        }
        EconomyData economy = EconomyData.get(actor.server);
        PlayerQuestData data = economy.peek(packet.id());
        if (data == null) {
            QuestService.fail(actor, "Профиль не найден.");
            return;
        }

        switch (packet.field()) {
            case 0 -> {
                int value;
                try {
                    value = Integer.parseInt(packet.value().trim());
                } catch (NumberFormatException exception) {
                    QuestService.fail(actor, "Репутация — число от 0 до " + PlayerQuestData.MAX_REPUTATION + ".");
                    return;
                }
                if (value < 0 || value > PlayerQuestData.MAX_REPUTATION) {
                    QuestService.fail(actor, "Репутация — число от 0 до " + PlayerQuestData.MAX_REPUTATION + ".");
                    return;
                }
                data.reputation = value;
            }
            case 1 -> {
                String naiv = packet.value().replaceAll("\\p{Cntrl}", " ").trim();
                data.naiv = naiv.length() > LeaderEntry.MAX_NAIV ? naiv.substring(0, LeaderEntry.MAX_NAIV) : naiv;
            }
            case 2 -> {
                int job;
                try {
                    job = Integer.parseInt(packet.value().trim());
                } catch (NumberFormatException exception) {
                    return;
                }
                if (job < 0 || job >= LeaderEntry.JOB_NAMES.length) {
                    return;
                }
                data.job = job;
            }
            default -> {
                return;
            }
        }
        economy.setDirty();
        markDirty();
        sendProfileTo(actor, packet.id());
    }

    // ------------------------------------------------------------------ «Настроить лидеры»

    public static void admin(Packets.LeaderAdminPacket packet, ServerPlayer actor) {
        if (!QuestService.isAdmin(actor)) {
            QuestService.fail(actor, "Настраивать лидеров могут только OP и игроки в креативе.");
            return;
        }
        MinecraftServer server = actor.server;
        EconomyData economy = EconomyData.get(server);
        Target target = resolveTarget(server, economy, packet.name().trim());
        if (target == null) {
            QuestService.fail(actor, "Игрок «" + packet.name().trim() + "» не найден.");
            return;
        }
        PlayerQuestData data = economy.peek(target.id());

        switch (packet.action()) {
            case ACTION_CREATE -> {
                PlayerQuestData created = economy.of(target.id());
                if (created.created) {
                    QuestService.fail(actor, "Профиль уже создан.");
                    return;
                }
                created.created = true;
                created.hidden = false;
                created.name = target.name();
                created.joinOrder = economy.nextJoinOrder();
                QuestService.ok(actor, "Профиль создан: " + target.name());
            }
            case ACTION_DELETE -> {
                if (data == null) {
                    QuestService.fail(actor, "У игрока нет профиля.");
                    return;
                }
                economy.remove(target.id());
                QuestService.ok(actor, "Профиль удалён вместе с данными: " + target.name());
            }
            case ACTION_DEACTIVATE -> {
                if (data == null || !data.created) {
                    QuestService.fail(actor, "У игрока нет профиля.");
                    return;
                }
                if (data.deactivated) {
                    QuestService.fail(actor, "Профиль уже деактивирован.");
                    return;
                }
                int rank = 0;
                for (Ranked item : rank(server)) {
                    if (item.id().equals(target.id())) {
                        rank = item.rank();
                        break;
                    }
                }
                data.frozenRank = Math.max(1, rank);
                data.deactivated = true;
                QuestService.ok(actor, "Профиль деактивирован: " + target.name());
            }
            case ACTION_ACTIVATE -> {
                if (data == null || !data.deactivated) {
                    QuestService.fail(actor, "Профиль не деактивирован.");
                    return;
                }
                data.deactivated = false;
                data.frozenRank = 0;
                QuestService.ok(actor, "Профиль активирован: " + target.name());
            }
            case ACTION_HIDE -> {
                if (data == null || !data.created) {
                    QuestService.fail(actor, "У игрока нет профиля.");
                    return;
                }
                data.hidden = true;
                QuestService.ok(actor, "Профиль скрыт: " + target.name());
            }
            case ACTION_SHOW -> {
                if (data == null || !data.hidden) {
                    QuestService.fail(actor, "Профиль не скрыт.");
                    return;
                }
                data.hidden = false;
                QuestService.ok(actor, "Профиль показан: " + target.name());
            }
            default -> {
                return;
            }
        }
        economy.setDirty();
        markDirty();
        QuestService.sendData(actor);
    }

    /** Ищет игрока по нику: онлайн, затем среди известных профилей, затем в кэше профилей сервера. */
    private static Target resolveTarget(MinecraftServer server, EconomyData economy, String name) {
        if (name.isEmpty()) {
            return null;
        }
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return new Target(online.getUUID(), online.getGameProfile().getName());
        }
        UUID known = economy.findByName(name);
        if (known != null) {
            PlayerQuestData data = economy.peek(known);
            return new Target(known, data == null || data.name.isEmpty() ? name : data.name);
        }
        GameProfileCache cache = server.getProfileCache();
        if (cache != null) {
            Optional<GameProfile> profile = cache.get(name);
            if (profile.isPresent()) {
                return new Target(profile.get().getId(), profile.get().getName());
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ настройки игрока

    public static void setting(Packets.SettingPacket packet, ServerPlayer player) {
        PlayerQuestData data = QuestService.data(player);
        if (packet.which() == 0) {
            data.currencyHidden = packet.value();
        } else if (packet.which() == 1) {
            data.notificationsHidden = packet.value();
        } else {
            return;
        }
        QuestService.markDirty(player);
        QuestService.sendData(player);
    }
}
