package com.unitsnnt.server;

import com.unitsnnt.UnitsNntMod;
import com.unitsnnt.lab.LabCommands;
import com.unitsnnt.lab.LabService;
import com.unitsnnt.quest.QuestRegistry;
import com.unitsnnt.shop.ShopRegistry;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;

/**
 * Серверные события: загрузка заданий, регистрация команд и синхронизация при входе.
 *
 * <p>Синхронизация при респавне и смене измерения не нужна: клиентские данные не сбрасываются,
 * а любое изменение сервер присылает сам.</p>
 */
@Mod.EventBusSubscriber(modid = UnitsNntMod.MOD_ID)
public final class ServerEvents {

    private ServerEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        QuestCommands.register(event.getDispatcher(), event.getBuildContext());
        LabCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        try {
            int count = QuestRegistry.load();
            UnitsNntMod.LOGGER.info("Загружено заданий: {} ({})", count, QuestRegistry.configFile());
        } catch (IOException exception) {
            UnitsNntMod.LOGGER.error("Не удалось загрузить задания", exception);
        }
        try {
            int count = ShopRegistry.load();
            UnitsNntMod.LOGGER.info("Загружено товаров: {} ({})", count, ShopRegistry.configFile());
        } catch (IOException exception) {
            UnitsNntMod.LOGGER.error("Не удалось загрузить магазин", exception);
        }
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        LabService.ensurePreloaded(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        QuestRegistry.clear();
        ShopRegistry.clear();
        QuestService.clearTransient();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LeaderService.ensureProfile(player);
            syncEverything(player);
            // Страховка: повторная отправка через секунду, если клиент ещё завершает вход.
            player.server.tell(new TickTask(player.server.getTickCount() + 20, () -> syncEverything(player)));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        QuestService.forget(event.getEntity().getUUID());
        LeaderService.markDirty(); // статус «Онлайн» сменился
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LeaderService.onPlayerDeath(player);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.getServer() != null) {
            LeaderService.onServerTick(event.getServer());
            ChipService.onServerTick(event.getServer());
        }
    }

    private static void syncEverything(ServerPlayer player) {
        QuestService.syncAll(player);
        PublicationService.sendSummaries(player);
        LeaderService.sendLeaders(player);
    }
}
