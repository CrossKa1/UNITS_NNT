package com.unitsnnt.client;

import com.unitsnnt.UnitsNntMod;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Клиентская конфигурация: {@code config/units_nnt-client.toml}.
 *
 * <p>Положение и анимация HUD-задания и запасные цвета главного меню. Картинки интерфейса
 * лежат отдельно, в папке {@code config/units_nnt/gui/} (см. {@link GuiAssets}).</p>
 */
public final class QuestHudConfig {

    public static final ForgeConfigSpec SPEC;

    /** Тип значения для экрана настроек. */
    public enum OptionType {
        INT,
        COLOR,
        TEXT
    }

    /**
     * Описание одной настройки для экрана настроек: подпись, подсказка, доступ к значению.
     */
    public record Option(String section, String label, String hint, OptionType type, int min, int max,
                         Supplier<String> getter, Consumer<String> setter, Supplier<String> defaultValue) {

        public boolean isValid(String text) {
            if (text == null) {
                return false;
            }
            return switch (this.type) {
                case INT -> {
                    try {
                        int number = Integer.parseInt(text.trim());
                        yield number >= this.min && number <= this.max;
                    } catch (NumberFormatException exception) {
                        yield false;
                    }
                }
                case COLOR -> parseColor(text) != null;
                case TEXT -> text.length() <= 260;
            };
        }
    }

    private static final List<Option> OPTIONS;

    private static final String DEFAULT_GREEN = "#FF0B3D1E";
    private static final int DEFAULT_GREEN_VALUE = 0xFF0B3D1E;

    private static final ForgeConfigSpec.IntValue OFFSET_RIGHT;
    private static final ForgeConfigSpec.IntValue OFFSET_TOP;
    private static final ForgeConfigSpec.IntValue MAX_WIDTH;
    private static final ForgeConfigSpec.IntValue BACKGROUND_OPACITY;
    private static final ForgeConfigSpec.IntValue ANIMATION_MILLIS;
    private static final ForgeConfigSpec.IntValue AUTO_HIDE_SECONDS;
    private static final ForgeConfigSpec.IntValue ANIMATE_BACKGROUND;
    private static final ForgeConfigSpec.DoubleValue TOAST_X;
    private static final ForgeConfigSpec.DoubleValue TOAST_Y;

    private static final ForgeConfigSpec.ConfigValue<String> MAIN_BACKGROUND_COLOR;
    private static final ForgeConfigSpec.ConfigValue<String> POPUP_BACKGROUND_COLOR;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.comment("Положение и размеры HUD-задания.").push("layout");
        OFFSET_RIGHT = builder
                .comment("Отступ от правого края экрана в пикселях GUI (с учётом масштаба интерфейса).")
                .defineInRange("offsetRight", 10, 0, 4096);
        OFFSET_TOP = builder
                .comment("Отступ от верхнего края экрана в пикселях GUI.")
                .defineInRange("offsetTop", 10, 0, 4096);
        MAX_WIDTH = builder
                .comment("Максимальная ширина текста в пикселях, после которой выполняется перенос строки.")
                .defineInRange("maxWidth", 200, 40, 1024);
        builder.pop();

        builder.comment("Внешний вид HUD-задания.").push("style");
        BACKGROUND_OPACITY = builder
                .comment("Непрозрачность чёрной подложки: 0 — полностью прозрачная, 255 — непрозрачная.")
                .defineInRange("backgroundOpacity", 128, 0, 255);
        builder.pop();

        builder.comment("Анимация появления и ухода HUD-задания.").push("animation");
        ANIMATION_MILLIS = builder
                .comment("Длительность выезда и ухода задания в миллисекундах.")
                .defineInRange("durationMillis", 400, 50, 5000);
        AUTO_HIDE_SECONDS = builder
                .comment("Через сколько секунд задание само уезжает с экрана. "
                        + "0 — задание висит, пока оно активно (список всегда доступен в меню).")
                .defineInRange("autoHideSeconds", 0, 0, 3600);
        builder.pop();

        builder.comment("Всплывающие уведомления. Положение задаётся перетаскиванием: "
                + "профиль → Настройки → Расположение уведомлений.").push("toast");
        TOAST_X = builder
                .comment("Горизонтальное положение: 0 — у левого края, 1 — у правого.")
                .defineInRange("positionX", 0.97, 0.0, 1.0);
        TOAST_Y = builder
                .comment("Вертикальное положение: 0 — сверху, 1 — снизу.")
                .defineInRange("positionY", 0.80, 0.0, 1.0);
        builder.pop();

        builder.comment("Запасные цвета главного меню (если в config/units_nnt/gui/ нет PNG). "
                + "Формат: #RRGGBB или #AARRGGBB. Картинки вместо цветов — в папке config/units_nnt/gui/.").push("gui");
        MAIN_BACKGROUND_COLOR = builder
                .comment("Цвет фона главного окна (по умолчанию тёмно-зелёный).")
                .define("mainBackgroundColor", DEFAULT_GREEN, QuestHudConfig::isValidColor);
        POPUP_BACKGROUND_COLOR = builder
                .comment("Цвет фона окна задания и диалогов (по умолчанию тёмно-зелёный).")
                .define("popupBackgroundColor", DEFAULT_GREEN, QuestHudConfig::isValidColor);
        ANIMATE_BACKGROUND = builder
                .comment("Анимация фона меню (плавное свечение отдельных цветов): 1 — включена, 0 — выключена.")
                .defineInRange("animateBackground", 1, 0, 1);
        builder.pop();

        SPEC = builder.build();

        final String hud = "HUD-задание";
        final String animation = "Анимация";
        final String menu = "Главное меню";
        OPTIONS = List.of(
                intOption(hud, "Отступ справа", "От правого края, px", OFFSET_RIGHT, 0, 4096),
                intOption(hud, "Отступ сверху", "От верхнего края, px", OFFSET_TOP, 0, 4096),
                intOption(hud, "Макс. ширина текста", "Дальше перенос строки, px", MAX_WIDTH, 40, 1024),
                intOption(hud, "Прозрачность подложки", "0 — прозрачная, 255 — плотная", BACKGROUND_OPACITY, 0, 255),
                intOption(animation, "Длительность", "Выезд и уход, мс", ANIMATION_MILLIS, 50, 5000),
                intOption(animation, "Автоскрытие", "Секунд до ухода, 0 — не скрывать", AUTO_HIDE_SECONDS, 0, 3600),
                intOption(menu, "Анимация фона", "1 — вкл, 0 — выкл", ANIMATE_BACKGROUND, 0, 1),
                stringOption(menu, "Цвет фона окна", "#RRGGBB или #AARRGGBB", MAIN_BACKGROUND_COLOR, OptionType.COLOR),
                stringOption(menu, "Цвет окна задания", "#RRGGBB или #AARRGGBB", POPUP_BACKGROUND_COLOR, OptionType.COLOR)
        );
    }

    private QuestHudConfig() {
    }

    // ------------------------------------------------------------------ HUD

    public static int offsetRight() {
        return getInt(OFFSET_RIGHT, 10);
    }

    public static int offsetTop() {
        return getInt(OFFSET_TOP, 10);
    }

    public static int maxWidth() {
        return getInt(MAX_WIDTH, 200);
    }

    public static int backgroundOpacity() {
        return getInt(BACKGROUND_OPACITY, 128);
    }

    public static int animationMillis() {
        return getInt(ANIMATION_MILLIS, 400);
    }

    public static int autoHideSeconds() {
        return getInt(AUTO_HIDE_SECONDS, 0);
    }

    // ------------------------------------------------------------------ главное меню

    public static boolean animateBackground() {
        return getInt(ANIMATE_BACKGROUND, 1) != 0;
    }

    public static double toastX() {
        try {
            return TOAST_X.get();
        } catch (Exception exception) {
            return 0.97;
        }
    }

    public static double toastY() {
        try {
            return TOAST_Y.get();
        } catch (Exception exception) {
            return 0.80;
        }
    }

    public static void setToastPosition(double x, double y) {
        TOAST_X.set(Math.max(0.0, Math.min(1.0, x)));
        TOAST_Y.set(Math.max(0.0, Math.min(1.0, y)));
        save();
    }

    public static int mainBackgroundColor() {
        return getColor(MAIN_BACKGROUND_COLOR);
    }

    public static int popupBackgroundColor() {
        return getColor(POPUP_BACKGROUND_COLOR);
    }

    // ------------------------------------------------------------------ экран настроек

    public static List<Option> options() {
        return OPTIONS;
    }

    /** Записывает конфиг на диск после изменения значений через {@link Option#setter()}. */
    public static void save() {
        try {
            SPEC.save();
        } catch (Exception exception) {
            UnitsNntMod.LOGGER.warn("Не удалось сохранить units_nnt-client.toml: {}", exception.toString());
        }
    }

    private static Option intOption(String section, String label, String hint,
                                    ForgeConfigSpec.IntValue value, int min, int max) {
        return new Option(section, label, hint, OptionType.INT, min, max,
                () -> String.valueOf(getInt(value, value.getDefault())),
                text -> value.set(Integer.parseInt(text.trim())),
                () -> String.valueOf(value.getDefault()));
    }

    private static Option stringOption(String section, String label, String hint,
                                       ForgeConfigSpec.ConfigValue<String> value, OptionType type) {
        return new Option(section, label, hint, type, 0, 0,
                () -> getString(value),
                text -> value.set(text.trim()),
                value::getDefault);
    }

    // ------------------------------------------------------------------ вспомогательное

    private static boolean isValidColor(Object value) {
        return value instanceof String text && parseColor(text) != null;
    }

    /** Разбирает #RRGGBB / #AARRGGBB (также 0x...). Для 6 цифр альфа = FF. */
    public static Integer parseColor(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        } else if (text.startsWith("0x") || text.startsWith("0X")) {
            text = text.substring(2);
        }
        try {
            if (text.length() == 6) {
                return 0xFF000000 | Integer.parseInt(text, 16);
            }
            if (text.length() == 8) {
                return (int) Long.parseLong(text, 16);
            }
        } catch (NumberFormatException ignored) {
            // вернём null ниже
        }
        return null;
    }

    private static int getColor(ForgeConfigSpec.ConfigValue<String> value) {
        Integer color = parseColor(getString(value));
        return color != null ? color : DEFAULT_GREEN_VALUE;
    }

    private static String getString(ForgeConfigSpec.ConfigValue<String> value) {
        try {
            String text = value.get();
            return text == null ? "" : text;
        } catch (Exception exception) {
            return "";
        }
    }

    private static int getInt(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (Exception exception) {
            return fallback;
        }
    }
}
