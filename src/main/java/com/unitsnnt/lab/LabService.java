package com.unitsnnt.lab;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Логика Лаборатории: точка спавна, телепортация туда и обратно, предзагрузка чанков.
 */
public final class LabService {

    private LabService() {
    }

    /** Мир Лаборатории; {@code null}, если датапак мода не загрузился. */
    public static ServerLevel level(MinecraftServer server) {
        return server.getLevel(UnitsDimensions.LAB);
    }

    public static boolean spawnSet(MinecraftServer server) {
        return LabData.get(server).spawnSet();
    }

    /** Задаёт точку спавна Лаборатории и предзагружает чанки. */
    public static boolean setSpawn(MinecraftServer server, BlockPos pos) {
        ServerLevel level = level(server);
        if (level == null) {
            return false;
        }
        LabData.get(server).setSpawn(pos);
        level.setDefaultSpawnPos(pos, 0.0F);
        preload(server);
        return true;
    }

    /**
     * Принудительно загружает квадрат 32 x 32 чанка вокруг (0, 0). Чанки держатся «форс-тикетами»,
     * поэтому остаются загруженными без игроков и после перезапуска сервера и не выгружаются.
     */
    public static void preload(MinecraftServer server) {
        ServerLevel level = level(server);
        if (level == null) {
            return;
        }
        int added = 0;
        for (int x = UnitsDimensions.PRELOAD_MIN_CHUNK; x <= UnitsDimensions.PRELOAD_MAX_CHUNK; x++) {
            for (int z = UnitsDimensions.PRELOAD_MIN_CHUNK; z <= UnitsDimensions.PRELOAD_MAX_CHUNK; z++) {
                if (level.setChunkForced(x, z, true)) {
                    added++;
                }
            }
        }
        LabData data = LabData.get(server);
        if (!data.preloaded()) {
            data.setPreloaded(true);
        }
        if (added > 0) {
            UnitsNntMod.LOGGER.info("Лаборатория: предзагружено чанков: {}", added);
        }
    }

    /** При старте сервера повторно проверяет, что чанки удерживаются (на случай удалённых данных мира). */
    public static void ensurePreloaded(MinecraftServer server) {
        if (LabData.get(server).preloaded()) {
            preload(server);
        }
    }

    /**
     * Телепортирует игрока в Лабораторию.
     *
     * @return текст ошибки или {@code null}, если всё получилось
     */
    public static String teleportIn(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel lab = level(server);
        if (lab == null) {
            return "Измерение «Лаборатория» не загружено (проверьте, что мод установлен на сервере).";
        }
        LabData data = LabData.get(server);
        if (!data.spawnSet()) {
            return "Точка спавна Лаборатории не задана. Используйте /worldspawnpoint <x y z>.";
        }

        preload(server);
        if (player.level().dimension() != UnitsDimensions.LAB) {
            data.setReturn(player.getUUID(), new LabData.ReturnPoint(
                    player.level().dimension().location().toString(),
                    player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot()));
        }
        BlockPos spawn = data.spawn();
        player.teleportTo(lab, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, player.getYRot(), 0.0F);
        return null;
    }

    /** Возвращает игрока туда, откуда его телепортировали в Лабораторию (или на спавн верхнего мира). */
    public static void teleportOut(ServerPlayer player) {
        MinecraftServer server = player.server;
        LabData data = LabData.get(server);
        LabData.ReturnPoint point = data.returnPoint(player.getUUID());
        if (point != null) {
            ResourceLocation id = ResourceLocation.tryParse(point.dimension());
            ServerLevel target = id == null ? null
                    : server.getLevel(ResourceKey.<Level>create(Registries.DIMENSION, id));
            if (target != null) {
                player.teleportTo(target, point.x(), point.y(), point.z(), point.yaw(), point.pitch());
                data.clearReturn(player.getUUID());
                return;
            }
        }
        ServerLevel overworld = server.overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        player.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0F, 0.0F);
        data.clearReturn(player.getUUID());
    }
}
