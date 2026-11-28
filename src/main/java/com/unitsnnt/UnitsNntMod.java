package com.unitsnnt;

import com.mojang.logging.LogUtils;
import com.unitsnnt.client.ClientSetup;
import com.unitsnnt.item.UnitsItems;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.server.ConfigMigration;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * UNITS_NNT 1.0.1 (Forge 1.20.1): квесты, валюта, магазин, газета и уведомления, лидеры, предметы.
 *
 * <p>Сервер хранит и проверяет всё важное (баланс, прогресс, публикации, профили), клиент показывает GUI.
 * Задания и товары лежат в {@code config/units_nnt/}, внешний вид GUI заменяется картинками из
 * {@code config/units_nnt/gui/} или ресурс-паком ({@code assets/units_nnt/textures/gui/}).</p>
 */
@Mod(UnitsNntMod.MOD_ID)
public final class UnitsNntMod {

    public static final String MOD_ID = "units_nnt";
    public static final Logger LOGGER = LogUtils.getLogger();

    public UnitsNntMod() {
        ConfigMigration.run();

        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        UnitsRules.init();
        UnitsItems.ITEMS.register(modBus);

        // Сетевой канал должен быть создан на обеих сторонах.
        QuestNetwork.register();

        // Клиентский конфиг и экран настроек (кнопка Config в списке модов)
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientSetup::register);
    }
}
