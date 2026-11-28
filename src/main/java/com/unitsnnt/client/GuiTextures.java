package com.unitsnnt.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.unitsnnt.UnitsNntMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Загрузка настраиваемых текстур меню: из ресурс-пака ({@code namespace:путь}) или из .png-файла
 * (абсолютный путь либо относительно {@code config/units_nnt/}). Результат кэшируется, чтобы
 * не читать диск каждый кадр; ошибка повторяется не чаще раза в несколько секунд.
 */
public final class GuiTextures {

    private static final Pattern RESOURCE_LOCATION = Pattern.compile("[a-z0-9_.-]+:[a-z0-9/._-]+");
    private static final long RETRY_AFTER_MILLIS = 5000L;

    /** Префикс «это точно файл»: путь не проверяется на похожесть на namespace:путь. */
    public static final String FILE_PREFIX = "file:";

    /** Загруженная текстура: адрес и размеры в пикселях. */
    public record Texture(ResourceLocation location, int width, int height) {
    }

    private record Entry(Texture texture, DynamicTexture dynamic, long retryAtMillis) {
    }

    private static final Map<String, Entry> CACHE = new HashMap<>();
    private static int dynamicCounter = 0;

    private GuiTextures() {
    }

    /**
     * Рисует текстуру растянутой на прямоугольник.
     *
     * @return {@code false}, если текстура не задана или не загрузилась (тогда рисуйте цвет)
     */
    public static boolean draw(GuiGraphics graphics, String spec, int x, int y, int width, int height) {
        Texture texture = resolve(spec);
        if (texture == null) {
            return false;
        }
        graphics.blit(texture.location(), x, y, width, height,
                0f, 0f, texture.width(), texture.height(), texture.width(), texture.height());
        return true;
    }

    /**
     * Рисует левую часть текстуры (шкала загрузки): {@code fraction} от 0 до 1.
     *
     * @return {@code false}, если текстуры нет
     */
    public static boolean drawPartial(GuiGraphics graphics, String spec, int x, int y, int width, int height,
                                      float fraction) {
        Texture texture = resolve(spec);
        if (texture == null) {
            return false;
        }
        float clamped = Math.max(0f, Math.min(1f, fraction));
        int shownWidth = Math.round(width * clamped);
        int shownTexels = Math.round(texture.width() * clamped);
        if (shownWidth > 0 && shownTexels > 0) {
            graphics.blit(texture.location(), x, y, shownWidth, height,
                    0f, 0f, shownTexels, texture.height(), texture.width(), texture.height());
        }
        return true;
    }

    /** Забывает одну текстуру (файл изменился или удалён) и освобождает видеопамять. */
    public static void invalidate(String spec) {
        Entry entry = CACHE.remove(spec == null ? "" : spec.trim());
        if (entry != null && entry.dynamic() != null) {
            entry.dynamic().close();
        }
    }

    /** Сбрасывает кэш (вызывается при перезагрузке ресурсов, F3+T). */
    public static void clear() {
        for (Entry entry : CACHE.values()) {
            if (entry.dynamic() != null) {
                entry.dynamic().close();
            }
        }
        CACHE.clear();
    }

    /** Находит текстуру (из ресурсов или файла) или {@code null}. Нужно для анимации. */
    public static Texture lookup(String spec) {
        return resolve(spec);
    }

    private static Texture resolve(String rawSpec) {
        if (rawSpec == null || rawSpec.isBlank()) {
            return null;
        }
        String spec = rawSpec.trim();
        long now = System.currentTimeMillis();

        Entry entry = CACHE.get(spec);
        if (entry != null) {
            if (entry.texture() != null || now < entry.retryAtMillis()) {
                return entry.texture();
            }
        }

        entry = load(spec, now);
        CACHE.put(spec, entry);
        return entry.texture();
    }

    private static Entry load(String spec, long now) {
        try {
            boolean explicitFile = spec.startsWith(FILE_PREFIX);
            if (!explicitFile && RESOURCE_LOCATION.matcher(spec).matches()) {
                ResourceLocation location = new ResourceLocation(spec);
                Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
                if (resource.isEmpty()) {
                    UnitsNntMod.LOGGER.warn("Текстура меню не найдена в ресурсах: {}", spec);
                    return new Entry(null, null, now + RETRY_AFTER_MILLIS);
                }
                try (InputStream stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
                    return new Entry(new Texture(location, image.getWidth(), image.getHeight()), null, 0L);
                }
            }

            Path path = Path.of(explicitFile ? spec.substring(FILE_PREFIX.length()) : spec);
            if (!path.isAbsolute()) {
                path = FMLPaths.CONFIGDIR.get().resolve("units_nnt").resolve(path);
            }
            try (InputStream stream = Files.newInputStream(path)) {
                NativeImage image = NativeImage.read(stream);
                int width = image.getWidth();
                int height = image.getHeight();
                DynamicTexture dynamic = new DynamicTexture(image);
                ResourceLocation location = new ResourceLocation(UnitsNntMod.MOD_ID, "dynamic/gui_" + dynamicCounter++);
                Minecraft.getInstance().getTextureManager().register(location, dynamic);
                return new Entry(new Texture(location, width, height), dynamic, 0L);
            }
        } catch (Exception exception) {
            UnitsNntMod.LOGGER.warn("Не удалось загрузить текстуру меню '{}': {}", spec, exception.toString());
            return new Entry(null, null, now + RETRY_AFTER_MILLIS);
        }
    }
}
