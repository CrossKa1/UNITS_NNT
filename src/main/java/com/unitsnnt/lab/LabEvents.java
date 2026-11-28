package com.unitsnnt.lab;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Правила Лаборатории: запрет естественного спавна и вход только после /worldspawnpoint.
 */
@Mod.EventBusSubscriber(modid = UnitsNntMod.MOD_ID)
public final class LabEvents {

    private LabEvents() {
    }

    /** Естественные способы появления существ, которые в Лаборатории запрещены. */
    private static boolean isNatural(MobSpawnType type) {
        return type == MobSpawnType.NATURAL || type == MobSpawnType.CHUNK_GENERATION
                || type == MobSpawnType.STRUCTURE || type == MobSpawnType.PATROL;
    }

    @SubscribeEvent
    public static void onSpawnPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getLevel().getLevel().dimension() == UnitsDimensions.LAB && isNatural(event.getSpawnType())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getLevel().getLevel().dimension() == UnitsDimensions.LAB && isNatural(event.getSpawnType())) {
            event.setSpawnCancelled(true);
        }
    }

    /** Попасть в Лабораторию (любым способом) можно только после установки точки спавна. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (event.getDimension() == UnitsDimensions.LAB && event.getEntity() instanceof ServerPlayer player
                && !LabService.spawnSet(player.server)) {
            event.setCanceled(true);
            player.sendSystemMessage(Component.literal(
                    "Лаборатория недоступна: точка спавна не задана (/worldspawnpoint)."));
        }
    }
}
