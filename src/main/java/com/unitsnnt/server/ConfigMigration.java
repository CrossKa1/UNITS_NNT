package com.unitsnnt.server;

import com.unitsnnt.UnitsNntMod;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.stream.Stream;

/**
 * Один раз переносит настройки со старого имени мода (config/quest_hud) на новое (config/units_nnt),
 * чтобы переименование не сбросило задания, товары, клиентский конфиг и картинки интерфейса.
 */
public final class ConfigMigration {

    private ConfigMigration() {
    }

    public static void run() {
        Path config = FMLPaths.CONFIGDIR.get();
        Path oldDir = config.resolve("quest_hud");
        Path newDir = config.resolve("units_nnt");
        try {
            copyIfMissing(oldDir.resolve("quests.json"), newDir.resolve("quests.json"));
            copyIfMissing(oldDir.resolve("shop.json"), newDir.resolve("shop.json"));
            copyIfMissing(config.resolve("quest_hud-client.toml"), config.resolve("units_nnt-client.toml"));

            Path oldGui = oldDir.resolve("gui");
            if (Files.isDirectory(oldGui)) {
                try (Stream<Path> files = Files.list(oldGui)) {
                    for (Path file : (Iterable<Path>) files::iterator) {
                        if (Files.isRegularFile(file) && file.getFileName().toString().endsWith(".png")) {
                            copyIfMissing(file, newDir.resolve("gui").resolve(file.getFileName().toString()));
                        }
                    }
                }
            }
        } catch (IOException | RuntimeException exception) {
            UnitsNntMod.LOGGER.warn("Не удалось перенести старые настройки quest_hud: {}", exception.toString());
        }
    }

    private static void copyIfMissing(Path from, Path to) throws IOException {
        if (Files.isRegularFile(from) && !Files.exists(to)) {
            Files.createDirectories(to.getParent());
            Files.copy(from, to, StandardCopyOption.COPY_ATTRIBUTES);
            UnitsNntMod.LOGGER.info("Перенесён файл настроек: {} -> {}", from.getFileName(), to);
        }
    }
}
