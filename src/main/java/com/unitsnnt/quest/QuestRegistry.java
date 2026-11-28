package com.unitsnnt.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.unitsnnt.UnitsNntMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Серверный реестр заданий. Источник данных: {@code config/units_nnt/quests.json}.
 *
 * <p>Файл создаётся с примерами при первом запуске. Правки командами {@code /questadmin ...}
 * сразу записываются обратно в файл; ручные правки подхватываются командой
 * {@code /questadmin reload}. Все вызовы идут из главного потока сервера.</p>
 */
public final class QuestRegistry {

    public static final int MAX_QUESTS = 256;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Map<String, QuestDefinition> QUESTS = new LinkedHashMap<>();

    private QuestRegistry() {
    }

    public static Path configFile() {
        return FMLPaths.CONFIGDIR.get().resolve("units_nnt").resolve("quests.json");
    }

    public static Collection<QuestDefinition> all() {
        return List.copyOf(QUESTS.values());
    }

    public static Collection<String> ids() {
        return List.copyOf(QUESTS.keySet());
    }

    public static QuestDefinition get(String id) {
        return id == null ? null : QUESTS.get(id);
    }

    public static int size() {
        return QUESTS.size();
    }

    public static void clear() {
        QUESTS.clear();
    }

    /**
     * Добавляет или заменяет задание и записывает файл.
     *
     * @return {@code false}, если файл записать не удалось (в памяти изменение всё равно применено)
     */
    public static boolean put(QuestDefinition definition) {
        QUESTS.put(definition.id(), definition);
        return saveQuietly();
    }

    public static boolean remove(String id) {
        if (QUESTS.remove(id) == null) {
            return false;
        }
        saveQuietly();
        return true;
    }

    /**
     * Читает файл заданий. При ошибке разбора текущий набор заданий остаётся нетронутым.
     *
     * @return количество загруженных заданий
     */
    public static int load() throws IOException {
        Path file = configFile();
        if (!Files.exists(file)) {
            write(file, defaults());
        }

        Map<String, QuestDefinition> loaded = new LinkedHashMap<>();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray array = root.has("quests") ? root.getAsJsonArray("quests") : new JsonArray();
            for (JsonElement element : array) {
                if (loaded.size() >= MAX_QUESTS) {
                    UnitsNntMod.LOGGER.warn("quests.json: лимит {} заданий, остальные пропущены", MAX_QUESTS);
                    break;
                }
                try {
                    QuestDefinition definition = parse(element.getAsJsonObject());
                    if (definition == null) {
                        continue;
                    }
                    if (loaded.containsKey(definition.id())) {
                        UnitsNntMod.LOGGER.warn("quests.json: повтор id '{}', задание пропущено", definition.id());
                        continue;
                    }
                    loaded.put(definition.id(), definition);
                } catch (RuntimeException exception) {
                    UnitsNntMod.LOGGER.warn("quests.json: некорректная запись задания пропущена: {}", exception.toString());
                }
            }
        } catch (JsonParseException | IllegalStateException exception) {
            throw new IOException("Некорректный quests.json: " + exception.getMessage(), exception);
        }

        QUESTS.clear();
        QUESTS.putAll(loaded);
        return loaded.size();
    }

    private static QuestDefinition parse(JsonObject object) {
        String id = object.has("id") ? object.get("id").getAsString().trim() : "";
        if (!QuestDefinition.ID_PATTERN.matcher(id).matches()) {
            UnitsNntMod.LOGGER.warn("quests.json: недопустимый id '{}' (разрешены A-Z a-z 0-9 _ . -, до {} символов)",
                    id, QuestDefinition.MAX_ID_LENGTH);
            return null;
        }
        String title = object.has("title") ? object.get("title").getAsString() : id;
        String description = object.has("description") ? object.get("description").getAsString() : "";
        long reward = object.has("reward") ? object.get("reward").getAsLong() : 0L;

        String icon = object.has("icon") ? object.get("icon").getAsString().trim() : "";
        if (!icon.isEmpty()) {
            ResourceLocation iconLocation = ResourceLocation.tryParse(icon);
            if (iconLocation == null || !ForgeRegistries.ITEMS.containsKey(iconLocation)) {
                UnitsNntMod.LOGGER.warn("quests.json: задание '{}': неизвестная иконка '{}', иконка убрана", id, icon);
                icon = "";
            } else {
                icon = iconLocation.toString();
            }
        }

        List<String> visibleTo = new ArrayList<>();
        if (object.has("visibleTo")) {
            for (JsonElement element : object.getAsJsonArray("visibleTo")) {
                visibleTo.add(element.getAsString());
            }
        }

        List<QuestRequirement> requirements = new ArrayList<>();
        if (object.has("requirements")) {
            for (JsonElement element : object.getAsJsonArray("requirements")) {
                JsonObject entry = element.getAsJsonObject();
                String itemId = entry.get("item").getAsString().trim();
                int count = entry.has("count") ? entry.get("count").getAsInt() : 1;
                ResourceLocation location = ResourceLocation.tryParse(itemId);
                if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
                    UnitsNntMod.LOGGER.warn("quests.json: задание '{}': неизвестный предмет '{}', требование пропущено",
                            id, itemId);
                    continue;
                }
                requirements.add(new QuestRequirement(location.toString(), count));
            }
        }
        boolean main = !object.has("main") || object.get("main").getAsBoolean();
        return new QuestDefinition(id, title, description, icon, reward, requirements, visibleTo, main);
    }

    private static boolean saveQuietly() {
        try {
            write(configFile(), new ArrayList<>(QUESTS.values()));
            return true;
        } catch (IOException exception) {
            UnitsNntMod.LOGGER.error("Не удалось записать quests.json", exception);
            return false;
        }
    }

    private static void write(Path file, Collection<QuestDefinition> quests) throws IOException {
        JsonArray array = new JsonArray();
        for (QuestDefinition quest : quests) {
            JsonObject object = new JsonObject();
            object.addProperty("id", quest.id());
            object.addProperty("title", quest.title());
            object.addProperty("description", quest.description());
            object.addProperty("icon", quest.icon());
            object.addProperty("main", quest.main());
            object.addProperty("reward", quest.reward());
            JsonArray visibleTo = new JsonArray();
            for (String name : quest.visibleTo()) {
                visibleTo.add(name);
            }
            object.add("visibleTo", visibleTo);
            JsonArray requirements = new JsonArray();
            for (QuestRequirement requirement : quest.requirements()) {
                JsonObject entry = new JsonObject();
                entry.addProperty("item", requirement.item());
                entry.addProperty("count", requirement.count());
                requirements.add(entry);
            }
            object.add("requirements", requirements);
            array.add(object);
        }
        JsonObject root = new JsonObject();
        root.add("quests", array);

        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static List<QuestDefinition> defaults() {
        return List.of(
                new QuestDefinition("first_steps", "&aПервые шаги", "Принеси 16 дубовых брёвен.",
                        "minecraft:oak_log", 100,
                        List.of(new QuestRequirement("minecraft:oak_log", 16)), List.of(), true),
                new QuestDefinition("miner", "&6Шахтёр", "Добудь железо и уголь для кузницы.",
                        "minecraft:iron_ingot", 250,
                        List.of(new QuestRequirement("minecraft:iron_ingot", 8),
                                new QuestRequirement("minecraft:coal", 16)), List.of(), false)
        );
    }

    /** Первый свободный id вида q1, q2, ... для заданий, созданных из GUI. */
    public static String nextFreeId() {
        for (int number = 1; number <= MAX_QUESTS + 1; number++) {
            String id = "q" + number;
            if (!QUESTS.containsKey(id)) {
                return id;
            }
        }
        return "q" + System.currentTimeMillis();
    }
}
