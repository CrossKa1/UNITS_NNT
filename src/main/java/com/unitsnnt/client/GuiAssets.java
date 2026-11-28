package com.unitsnnt.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.unitsnnt.UnitsNntMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Картинки интерфейса. Для каждого элемента берётся первая найденная картинка:
 * <ol>
 *   <li>файл из папки {@code config/units_nnt/gui/} (самый высокий приоритет);</li>
 *   <li>текстура {@code assets/units_nnt/textures/gui/} — встроенная в мод (зелёная по умолчанию),
 *       её можно заменить ресурс-паком;</li>
 *   <li>если ничего нет — рисуется запасной вид кодом.</li>
 * </ol>
 * При первом открытии меню создаются README.txt и папка {@code _templates} с копиями встроенных текстур.
 * Изменения в папке подхватываются при следующем открытии меню.
 */
public final class GuiAssets {

    /** Базовый размер окна, под который рассчитаны все размеры (в GUI-пикселях). */
    public static final int BASE_WINDOW_WIDTH = 400;
    public static final int BASE_WINDOW_HEIGHT = 260;

    /** Элементы интерфейса: имя файла, базовый размер и цвета запасного шаблона. */
    public enum Element {
        WINDOW("window.png", 400, 260, 0xFF0B3D1E, 0xFF2E8B4F, "Фон главного окна"),
        SIDEBAR("sidebar.png", 72, 260, 0xFF082E17, 0xFF2E8B4F, "Левая панель с вкладками и балансом"),
        TAB("tab.png", 60, 24, 0xFF14522B, 0xFF2E8B4F, "Вкладка (Магазин / Квесты / Публикации / Лидеры)"),
        TAB_SELECTED("tab_selected.png", 60, 24, 0xFF1F7A3C, 0xFF55C27D, "Выбранная вкладка"),
        BUTTON("button.png", 110, 20, 0xFF3A5A45, 0xFF7FB892, "Обычная кнопка (растягивается под размер кнопки)"),
        BUTTON_DISABLED("button_disabled.png", 110, 20, 0xFF26332B, 0xFF4A5A50, "Недоступная кнопка"),
        CREATE_BUTTON("create_button.png", 16, 16, 0xFF1F7A3C, 0xFF55C27D, "Значок «+» для креатива (товар / задание)"),
        SHOP_SLOT("shop_slot.png", 37, 46, 0xFF14522B, 0xFF2E8B4F, "Ячейка товара в ассортименте"),
        SHOP_SLOT_SELECTED("shop_slot_selected.png", 37, 46, 0xFF1F7A3C, 0xFFFFD84A, "Выбранная ячейка товара"),
        PURCHASE_PANEL("purchase_panel.png", 122, 232, 0xFF0F4526, 0xFF2E8B4F, "Правая панель покупки"),
        PURCHASE_PREVIEW("purchase_preview.png", 122, 92, 0xFF072A15, 0xFF14522B, "Область предмета в панели покупки (темнее)"),
        QUEST_CARD("quest_card.png", 308, 40, 0xFF14522B, 0xFF2E8B4F, "Карточка задания в списке"),
        POST_CARD("post_card.png", 308, 40, 0xFF12503A, 0xFF3CA078, "Карточка публикации / уведомления в списке"),
        POPUP("popup.png", 270, 200, 0xFF0B3D1E, 0xFF55C27D, "Окно задания и все диалоги"),
        SLOT("slot.png", 18, 18, 0xFF0A2E17, 0xFF2E8B4F, "Слот предмета (выбор из инвентаря)"),
        SLIDER("slider.png", 110, 16, 0xFF0A2E17, 0xFF2E8B4F, "Полоса ползунка количества"),
        SLIDER_HANDLE("slider_handle.png", 8, 16, 0xFF7FB892, 0xFFFFFFFF, "Бегунок ползунка"),
        CURRENCY("currency.png", 16, 16, 0xFFE6C84A, 0xFF000000, "Иконка валюты"),
        LEADER_CELL("leader_cell.png", 62, 46, 0xFF14522B, 0xFF2E8B4F, "Ячейка игрока в лидерах (голова, ник, валюта)"),
        FRAME_GOLD("frame_gold.png", 62, 46, 0x00000000, 0xFFFFCE28, "Золотая рамка 1 места (прозрачный центр)"),
        FRAME_SILVER("frame_silver.png", 62, 46, 0x00000000, 0xFFBEC4CE, "Серебряная рамка 2 места"),
        FRAME_COPPER("frame_copper.png", 62, 46, 0x00000000, 0xFFC87838, "Медная рамка 3 места"),
        FRAME_GRAY("frame_gray.png", 62, 46, 0x00000000, 0xFF787878, "Серая рамка 4 и 5 места"),
        PROFILE_ICON("profile_icon.png", 16, 16, 0x00000000, 0xFFEBFFF0, "Иконка кнопки «Профиль»"),
        SETTINGS_ICON("settings_icon.png", 16, 16, 0x00000000, 0xFFEBFFF0, "Иконка кнопки «Настройки»"),
        WINDOW_GRAY("window_gray.png", 400, 260, 0xFF3A3A3A, 0xFF8A8A8A, "Стартовый экран деактивированного профиля (серая палитра)"),
        BUTTON_GRAY("button_gray.png", 110, 20, 0xFF4A4A4A, 0xFF9A9A9A, "Кнопка «Войти в систему» при деактивированном профиле"),
        LOADING_BAR("loading_bar.png", 160, 10, 0xFF082E17, 0xFF2E8B4F, "Шкала загрузки (подложка)"),
        LOADING_FILL("loading_fill.png", 160, 10, 0xFF78E2A0, 0xFF000000, "Шкала загрузки (заполнение, рисуется слева направо)"),
        CHIP_SLOT("chip_slot.png", 20, 20, 0xFF082E17, 0xFF55C27D, "Слот для чипа во вкладке «Улучшения»");

        public final String file;
        public final int width;
        public final int height;
        final int fill;
        final int border;
        final String description;

        Element(String file, int width, int height, int fill, int border, String description) {
            this.file = file;
            this.width = width;
            this.height = height;
            this.fill = fill;
            this.border = border;
            this.description = description;
        }
    }

    /** Анимированная текстура «три скачущие точки» (кадры друг под другом + .mcmeta). */
    public static final String DOTS_FILE = "bouncing_dots.png";
    public static final String RESOURCE_PREFIX = UnitsNntMod.MOD_ID + ":textures/gui/";

    private static final long SCAN_INTERVAL_MILLIS = 1000L;

    private static final Map<Element, Long> PRESENT = new EnumMap<>(Element.class);
    private static long lastScanMillis;
    private static boolean initialized;

    private GuiAssets() {
    }

    public static Path folder() {
        return FMLPaths.CONFIGDIR.get().resolve(UnitsNntMod.MOD_ID).resolve("gui");
    }

    /**
     * Сканирует папку (не чаще раза в секунду): при первом вызове создаёт README и шаблоны,
     * дальше замечает добавленные, изменённые и удалённые файлы.
     */
    public static void refresh() {
        long now = System.currentTimeMillis();
        if (now - lastScanMillis < SCAN_INTERVAL_MILLIS) {
            return;
        }
        lastScanMillis = now;

        Path directory = folder();
        try {
            if (!initialized) {
                initialized = true;
                createFolder(directory);
            }
            for (Element element : Element.values()) {
                Path file = directory.resolve(element.file);
                if (Files.isRegularFile(file)) {
                    long modified = Files.getLastModifiedTime(file).toMillis();
                    Long previous = PRESENT.put(element, modified);
                    if (previous != null && previous.longValue() != modified) {
                        GuiTextures.invalidate(specOf(file));
                    }
                } else if (PRESENT.remove(element) != null) {
                    GuiTextures.invalidate(specOf(file));
                }
            }
        } catch (IOException | RuntimeException exception) {
            UnitsNntMod.LOGGER.warn("Не удалось прочитать папку интерфейса {}: {}", directory, exception.toString());
        }
    }

    /**
     * Рисует картинку элемента, растянутую на прямоугольник.
     *
     * @return {@code false}, если картинки нет вообще (тогда рисуйте запасной вид кодом)
     */
    public static boolean draw(GuiGraphics graphics, Element element, int x, int y, int width, int height) {
        if (PRESENT.containsKey(element)
                && GuiTextures.draw(graphics, specOf(folder().resolve(element.file)), x, y, width, height)) {
            return true;
        }
        return GuiTextures.draw(graphics, RESOURCE_PREFIX + element.file, x, y, width, height);
    }

    /** Рисует левую часть картинки элемента (для шкалы загрузки). */
    public static boolean drawPartial(GuiGraphics graphics, Element element, int x, int y, int width, int height,
                                      float fraction) {
        if (PRESENT.containsKey(element)
                && GuiTextures.drawPartial(graphics, specOf(folder().resolve(element.file)), x, y, width, height, fraction)) {
            return true;
        }
        return GuiTextures.drawPartial(graphics, RESOURCE_PREFIX + element.file, x, y, width, height, fraction);
    }

    public static String specOf(Path file) {
        return GuiTextures.FILE_PREFIX + file.toAbsolutePath();
    }

    // ------------------------------------------------------------------ создание папки

    private static void createFolder(Path directory) throws IOException {
        Path templates = directory.resolve("_templates");
        Files.createDirectories(templates);

        Path readme = directory.resolve("README.txt");
        if (!Files.exists(readme)) {
            Files.writeString(readme, readmeText(), StandardCharsets.UTF_8);
        }

        for (Element element : Element.values()) {
            Path template = templates.resolve(element.file);
            if (Files.exists(template)) {
                continue;
            }
            try {
                if (!copyResource(element.file, template)) {
                    writeTemplate(template, element);
                }
            } catch (IOException | RuntimeException exception) {
                UnitsNntMod.LOGGER.warn("Не удалось создать шаблон {}: {}", element.file, exception.toString());
            }
        }
        for (String name : new String[]{DOTS_FILE, DOTS_FILE + ".mcmeta"}) {
            Path template = templates.resolve(name);
            if (!Files.exists(template)) {
                try {
                    copyResource(name, template);
                } catch (IOException | RuntimeException exception) {
                    UnitsNntMod.LOGGER.warn("Не удалось создать шаблон {}: {}", name, exception.toString());
                }
            }
        }
    }

    /** Копирует встроенную текстуру мода в шаблоны, чтобы пользователь рисовал поверх настоящего вида. */
    private static boolean copyResource(String file, Path target) throws IOException {
        ResourceLocation location = new ResourceLocation(UnitsNntMod.MOD_ID, "textures/gui/" + file);
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(location);
        if (resource.isEmpty()) {
            return false;
        }
        try (InputStream stream = resource.get().open()) {
            Files.copy(stream, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return true;
    }

    /** Запасной шаблон: однотонная плашка с рамкой, размер в 2 раза больше базового. */
    private static void writeTemplate(Path target, Element element) throws IOException {
        int width = element.width * 2;
        int height = element.height * 2;
        int fill = toAbgr(element.fill);
        int border = toAbgr(element.border);
        try (NativeImage image = new NativeImage(NativeImage.Format.RGBA, width, height, true)) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    boolean edge = x < 2 || y < 2 || x >= width - 2 || y >= height - 2;
                    image.setPixelRGBA(x, y, edge ? border : fill);
                }
            }
            image.writeToFile(target);
        }
    }

    private static int toAbgr(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        return (a << 24) | (b << 16) | (g << 8) | r;
    }

    private static String readmeText() {
        StringBuilder text = new StringBuilder();
        text.append("UNITS_NNT - папка интерфейса\n");
        text.append("============================\n\n");
        text.append("Положите сюда PNG с именем из таблицы ниже - и этот элемент меню будет нарисован\n");
        text.append("вашей картинкой. Нет файла - берётся встроенная зелёная текстура мода.\n\n");
        text.append("Порядок выбора картинки для каждого элемента:\n");
        text.append("  1. файл из этой папки (config/units_nnt/gui/)  - самый высокий приоритет;\n");
        text.append("  2. ресурс-пак: assets/units_nnt/textures/gui/<имя файла>;\n");
        text.append("  3. встроенная текстура мода.\n\n");
        text.append("Папка _templates содержит копии встроенных текстур правильного размера. Скопируйте\n");
        text.append("нужный файл на уровень выше (в эту папку), нарисуйте поверх и сохраните. Изменения\n");
        text.append("подхватываются при следующем открытии меню (клавиша J), перезапуск не нужен.\n\n");
        text.append("РАЗРЕШЕНИЕ\n----------\n");
        text.append("Базовый размер окна: ").append(BASE_WINDOW_WIDTH).append(" x ").append(BASE_WINDOW_HEIGHT)
                .append(" GUI-пикселей (так оно выглядит при достаточно большом экране).\n");
        text.append("Рисуйте в любом КРАТНОМ размере с теми же пропорциями:\n");
        text.append("  x1 - ").append(BASE_WINDOW_WIDTH).append(" x ").append(BASE_WINDOW_HEIGHT)
                .append("  (пиксель в пиксель, но грубо)\n");
        text.append("  x2 - ").append(BASE_WINDOW_WIDTH * 2).append(" x ").append(BASE_WINDOW_HEIGHT * 2)
                .append("  (рекомендуется, именно такие лежат в _templates)\n");
        text.append("  x4 - ").append(BASE_WINDOW_WIDTH * 4).append(" x ").append(BASE_WINDOW_HEIGHT * 4)
                .append("  (максимальная чёткость при масштабе GUI 4)\n");
        text.append("То же правило для остальных файлов: берите базовый размер из таблицы и умножайте\n");
        text.append("на 2 или 4. Если экран маленький, окно уменьшается, и текстуры сжимаются вместе с ним,\n");
        text.append("поэтому важны пропорции, а не точное число пикселей. Поддерживается прозрачность.\n\n");
        text.append("ФАЙЛЫ (базовый размер, ширина x высота)\n---------------------------------------\n");
        for (Element element : Element.values()) {
            text.append(String.format("%-26s %3d x %-3d  %s%n", element.file, element.width, element.height,
                    element.description));
        }
        text.append("\nАНИМАЦИЯ «три скачущие точки» (пустой стартовый экран)\n");
        text.append("-----------------------------------------------------\n");
        text.append(String.format("%-26s кадры ОДИН ПОД ДРУГИМ в одном PNG (шаблон: кадр 48 x 24, 12 кадров)%n", DOTS_FILE));
        text.append(String.format("%-26s параметры анимации в формате Minecraft:%n", DOTS_FILE + ".mcmeta"));
        text.append("    {\"animation\": {\"width\": 48, \"height\": 24, \"frametime\": 2}}\n");
        text.append("    width/height - размер одного кадра (если нет - кадр квадратный),\n");
        text.append("    frametime - длительность кадра в тиках (1 тик = 0,05 с): это и есть скорость.\n");
        text.append("    Амплитуду прыжка вы рисуете сами в кадрах. Файл .mcmeta кладите рядом с PNG.\n");
        text.append("\nНе заменяются файлами: поля ввода текста и подписи. Цвета окна и окна задания\n");
        text.append("(если нет ни одной картинки) задаются в units_nnt-client.toml или кнопкой Config в списке модов.\n");
        return text.toString();
    }
}
