package com.unitsnnt.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.unitsnnt.UnitsNntMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Серверный реестр товаров. Источник данных: {@code config/units_nnt/shop.json}.
 * Позиции добавляются из креатива через GUI, а удалять их можно командой
 * {@code /questadmin shop remove} или правкой файла. Все вызовы идут из главного потока сервера.
 */
public final class ShopRegistry {

    public static final int MAX_LISTINGS = 256;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final List<ShopListing> LISTINGS = new ArrayList<>();
    private static long nextId = 1L;

    private ShopRegistry() {
    }

    public static Path configFile() {
        return FMLPaths.CONFIGDIR.get().resolve("units_nnt").resolve("shop.json");
    }

    public static List<ShopListing> all() {
        return List.copyOf(LISTINGS);
    }

    public static ShopListing get(long id) {
        for (ShopListing listing : LISTINGS) {
            if (listing.id() == id) {
                return listing;
            }
        }
        return null;
    }

    public static int size() {
        return LISTINGS.size();
    }

    public static void clear() {
        LISTINGS.clear();
        nextId = 1L;
    }

    /** @return новая позиция либо {@code null}, если достигнут лимит */
    public static ShopListing add(ItemStack stack, long price, String description) {
        if (LISTINGS.size() >= MAX_LISTINGS) {
            return null;
        }
        ItemStack sample = stack.copy();
        sample.setCount(1);
        ShopListing listing = new ShopListing(nextId++, sample, price, description);
        LISTINGS.add(listing);
        saveQuietly();
        return listing;
    }

    public static boolean remove(long id) {
        ShopListing listing = get(id);
        if (listing == null) {
            return false;
        }
        LISTINGS.remove(listing);
        saveQuietly();
        return true;
    }

    public static int load() throws IOException {
        Path file = configFile();
        if (!Files.exists(file)) {
            write(file, List.of());
        }

        List<ShopListing> loaded = new ArrayList<>();
        long maxId = 0L;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray array = root.has("listings") ? root.getAsJsonArray("listings") : new JsonArray();
            for (JsonElement element : array) {
                if (loaded.size() >= MAX_LISTINGS) {
                    break;
                }
                try {
                    ShopListing listing = parse(element.getAsJsonObject());
                    if (listing != null) {
                        loaded.add(listing);
                        maxId = Math.max(maxId, listing.id());
                    }
                } catch (RuntimeException exception) {
                    UnitsNntMod.LOGGER.warn("shop.json: некорректная запись пропущена: {}", exception.toString());
                }
            }
        } catch (JsonParseException | IllegalStateException exception) {
            throw new IOException("Некорректный shop.json: " + exception.getMessage(), exception);
        }

        LISTINGS.clear();
        LISTINGS.addAll(loaded);
        nextId = maxId + 1L;
        return loaded.size();
    }

    private static ShopListing parse(JsonObject object) {
        ResourceLocation location = ResourceLocation.tryParse(object.get("item").getAsString().trim());
        if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
            UnitsNntMod.LOGGER.warn("shop.json: неизвестный предмет '{}', позиция пропущена", object.get("item"));
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(location);
        ItemStack stack = new ItemStack(item);
        if (object.has("nbt")) {
            try {
                CompoundTag tag = TagParser.parseTag(object.get("nbt").getAsString());
                stack.setTag(tag);
            } catch (Exception exception) {
                UnitsNntMod.LOGGER.warn("shop.json: некорректный nbt у '{}', nbt отброшен", location);
            }
        }
        long id = object.has("id") ? object.get("id").getAsLong() : nextId++;
        long price = Math.max(1L, Math.min(ShopListing.MAX_PRICE, object.get("price").getAsLong()));
        String description = object.has("description") ? object.get("description").getAsString() : "";
        if (description.length() > ShopListing.MAX_DESCRIPTION_LENGTH) {
            description = description.substring(0, ShopListing.MAX_DESCRIPTION_LENGTH);
        }
        return new ShopListing(id, stack, price, description);
    }

    private static void saveQuietly() {
        try {
            write(configFile(), LISTINGS);
        } catch (IOException exception) {
            UnitsNntMod.LOGGER.error("Не удалось записать shop.json", exception);
        }
    }

    private static void write(Path file, List<ShopListing> listings) throws IOException {
        JsonArray array = new JsonArray();
        for (ShopListing listing : listings) {
            JsonObject object = new JsonObject();
            object.addProperty("id", listing.id());
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(listing.stack().getItem());
            object.addProperty("item", key == null ? "minecraft:air" : key.toString());
            if (listing.stack().hasTag()) {
                object.addProperty("nbt", listing.stack().getTag().toString());
            }
            object.addProperty("price", listing.price());
            object.addProperty("description", listing.description());
            array.add(object);
        }
        JsonObject root = new JsonObject();
        root.add("listings", array);

        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
