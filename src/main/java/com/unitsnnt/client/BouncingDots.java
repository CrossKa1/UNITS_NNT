package com.unitsnnt.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.unitsnnt.UnitsNntMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

/**
 * Анимация «три скачущие точки» на пустом стартовом экране.
 *
 * <p>Текстура — кадры один под другим; настройки в {@code bouncing_dots.png.mcmeta} (формат анимации
 * Minecraft: width, height, frametime). Файл можно подменить: {@code config/units_nnt/gui/bouncing_dots.png}
 * (+ {@code .mcmeta}) или ресурс-паком {@code assets/units_nnt/textures/gui/bouncing_dots.png}.</p>
 */
public final class BouncingDots {

    private record Animation(GuiTextures.Texture texture, int frameWidth, int frameHeight, int frames, int frameTicks) {
    }

    private static final long CHECK_INTERVAL_MILLIS = 1000L;
    private static final long TICK_MILLIS = 50L;

    private static Animation animation;
    private static String loadedSpec = "";
    private static long loadedModified = -1L;
    private static long lastCheckMillis;

    private BouncingDots() {
    }

    public static void clear() {
        animation = null;
        loadedSpec = "";
        loadedModified = -1L;
        lastCheckMillis = 0L;
    }

    /** Рисует текущий кадр по центру области. */
    public static void render(GuiGraphics graphics, int centerX, int centerY, int scale) {
        Animation current = current();
        if (current == null) {
            return;
        }
        int frame = (int) ((System.currentTimeMillis() / (current.frameTicks() * TICK_MILLIS)) % current.frames());
        int width = current.frameWidth() * scale;
        int height = current.frameHeight() * scale;
        GuiTextures.Texture texture = current.texture();
        graphics.blit(texture.location(), centerX - width / 2, centerY - height / 2, width, height,
                0f, (float) (frame * current.frameHeight()), current.frameWidth(), current.frameHeight(),
                texture.width(), texture.height());
    }

    private static Animation current() {
        long now = System.currentTimeMillis();
        if (animation != null && now - lastCheckMillis < CHECK_INTERVAL_MILLIS) {
            return animation;
        }
        lastCheckMillis = now;

        Path file = GuiAssets.folder().resolve(GuiAssets.DOTS_FILE);
        boolean custom = Files.isRegularFile(file);
        String spec = custom ? GuiAssets.specOf(file) : GuiAssets.RESOURCE_PREFIX + GuiAssets.DOTS_FILE;
        long modified = -1L;
        if (custom) {
            try {
                modified = Files.getLastModifiedTime(file).toMillis();
            } catch (IOException ignored) {
                // оставим -1
            }
        }
        if (animation != null && spec.equals(loadedSpec) && modified == loadedModified) {
            return animation;
        }
        if (custom && spec.equals(loadedSpec) && modified != loadedModified) {
            GuiTextures.invalidate(spec);
        }

        GuiTextures.Texture texture = GuiTextures.lookup(spec);
        if (texture == null) {
            animation = null;
            return null;
        }

        int frameWidth = texture.width();
        int frameHeight = texture.width(); // по умолчанию кадр квадратный
        int frameTicks = 1;
        JsonObject meta = readMeta(file, custom);
        if (meta != null && meta.has("animation") && meta.get("animation").isJsonObject()) {
            JsonObject anim = meta.getAsJsonObject("animation");
            frameWidth = anim.has("width") ? Math.max(1, anim.get("width").getAsInt()) : frameWidth;
            frameHeight = anim.has("height") ? Math.max(1, anim.get("height").getAsInt())
                    : (anim.has("width") ? frameWidth : frameHeight);
            frameTicks = anim.has("frametime") ? Math.max(1, anim.get("frametime").getAsInt()) : 1;
        }
        frameWidth = Math.min(frameWidth, texture.width());
        frameHeight = Math.min(frameHeight, texture.height());
        int frames = Math.max(1, texture.height() / frameHeight);

        animation = new Animation(texture, frameWidth, frameHeight, frames, frameTicks);
        loadedSpec = spec;
        loadedModified = modified;
        return animation;
    }

    private static JsonObject readMeta(Path file, boolean custom) {
        try {
            if (custom) {
                Path meta = file.resolveSibling(file.getFileName() + ".mcmeta");
                if (Files.isRegularFile(meta)) {
                    return JsonParser.parseString(Files.readString(meta, StandardCharsets.UTF_8)).getAsJsonObject();
                }
                return null;
            }
            ResourceLocation location = new ResourceLocation(UnitsNntMod.MOD_ID,
                    "textures/gui/" + GuiAssets.DOTS_FILE + ".mcmeta");
            Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
            if (resource.isEmpty()) {
                return null;
            }
            try (Reader reader = resource.get().openAsReader()) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (IOException | RuntimeException exception) {
            UnitsNntMod.LOGGER.warn("Не удалось прочитать .mcmeta анимации точек: {}", exception.toString());
            return null;
        }
    }
}
