package com.unitsnnt.client;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;

/**
 * Клиентская инициализация: клиентский конфиг и кнопка Config в списке модов.
 * Вызывается только на стороне клиента.
 */
public final class ClientSetup {

    private ClientSetup() {
    }

    public static void register() {
        ModLoadingContext context = ModLoadingContext.get();

        // Клиентский конфиг: config/units_nnt-client.toml
        context.registerConfig(ModConfig.Type.CLIENT, QuestHudConfig.SPEC, "units_nnt-client.toml");

        // Кнопка «Config» в списке модов открывает наш экран настроек.
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new ClientConfigScreen(parent)));
    }
}
