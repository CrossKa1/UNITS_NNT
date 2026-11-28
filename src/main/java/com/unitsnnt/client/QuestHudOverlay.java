package com.unitsnnt.client;

import com.unitsnnt.UnitsNntMod;
import com.unitsnnt.quest.QuestDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Рендер HUD-задания в правом верхнем углу экрана.
 *
 * <p>Показывается только текст (заголовок и описание) самого нового активного задания.
 * Задание выезжает из-за правого края и так же плавно уезжает, когда выполнено или сброшено.
 * Анимация считается по реальному времени кадра, поэтому не зависит от FPS.</p>
 */
@Mod.EventBusSubscriber(modid = UnitsNntMod.MOD_ID, value = Dist.CLIENT)
public final class QuestHudOverlay {

    private static final int PADDING = 4;
    private static final int GAP = 2;

    private static final int COLOR_TITLE = 0xFFFFFFFF;
    private static final int COLOR_DESCRIPTION = 0xFFD0D0D0;

    /** Защита от скачка анимации после долгой паузы между кадрами (F1, лаг). */
    private static final long MAX_FRAME_DELTA_NANOS = 100_000_000L;

    private record Content(String title, String description) {
    }

    /** Что сейчас нарисовано. Может быть уходящим заданием, пока уже пришло новое. */
    private static Content shown;
    /** Задание, которое уже само уехало по таймеру autoHideSeconds. */
    private static Content autoHidden;
    /** 0 — полностью за краем экрана, 1 — на своём месте. */
    private static float slide;
    private static long lastFrameNanos;
    private static boolean timerRunning;
    private static long timerStartNanos;

    private QuestHudOverlay() {
    }

    /** Сброс анимации при выходе с сервера. */
    public static void reset() {
        shown = null;
        autoHidden = null;
        slide = 0f;
        lastFrameNanos = 0L;
        timerRunning = false;
    }

    @SubscribeEvent
    public static void onRenderGuiOverlay(RenderGuiOverlayEvent.Post event) {
        if (event.getOverlay().id() == null || !event.getOverlay().id().equals(VanillaGuiOverlay.HOTBAR.id())) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui) {
            return;
        }

        updateAnimation(wantedContent());

        if (shown == null || slide <= 0f) {
            return;
        }
        // Пока открыто меню, HUD под ним не рисуем, чтобы не перекрывать окно.
        if (minecraft.screen instanceof MainMenuScreen) {
            return;
        }

        draw(event.getGuiGraphics(), minecraft.font, shown,
                event.getWindow().getGuiScaledWidth(), event.getWindow().getGuiScaledHeight());
    }

    /** Что нужно показывать прямо сейчас (самое новое активное задание); null — ничего. */
    private static Content wantedContent() {
        QuestDefinition quest = ClientData.tracked();
        if (quest == null) {
            return null;
        }
        if (quest.title().isBlank() && quest.description().isBlank()) {
            return null;
        }
        return new Content(quest.title(), quest.description());
    }

    private static void updateAnimation(Content wanted) {
        long now = System.nanoTime();
        long delta = lastFrameNanos == 0L ? 0L : Math.min(now - lastFrameNanos, MAX_FRAME_DELTA_NANOS);
        lastFrameNanos = now;

        if (wanted == null) {
            autoHidden = null;
        } else if (wanted.equals(autoHidden)) {
            wanted = null;
        }

        if (shown == null) {
            shown = wanted;
            slide = 0f;
            timerRunning = false;
        }

        boolean visible = shown != null && shown.equals(wanted);
        float step = (float) delta / (QuestHudConfig.animationMillis() * 1_000_000f);
        slide = Mth.clamp(slide + (visible ? step : -step), 0f, 1f);

        if (visible && slide >= 1f) {
            if (!timerRunning) {
                timerRunning = true;
                timerStartNanos = now;
            }
            long autoHideNanos = QuestHudConfig.autoHideSeconds() * 1_000_000_000L;
            if (autoHideNanos > 0L && now - timerStartNanos >= autoHideNanos) {
                autoHidden = shown;
            }
        } else {
            timerRunning = false;
        }

        // Старое задание полностью уехало: подставляем новое (оно выедет на следующем кадре)
        // либо очищаем, если показывать больше нечего.
        if (!visible && slide <= 0f) {
            shown = wanted;
        }
    }

    private static void draw(GuiGraphics graphics, Font font, Content content, int screenWidth, int screenHeight) {
        int maxWidth = Math.max(40, QuestHudConfig.maxWidth());

        List<FormattedCharSequence> titleLines = split(font, content.title(), maxWidth);
        List<FormattedCharSequence> descriptionLines = split(font, content.description(), maxWidth);
        if (titleLines.isEmpty() && descriptionLines.isEmpty()) {
            return;
        }

        // --- расчёт размеров -------------------------------------------------
        int titleHeight = titleLines.size() * font.lineHeight;
        int descriptionHeight = descriptionLines.size() * font.lineHeight;
        boolean both = !titleLines.isEmpty() && !descriptionLines.isEmpty();
        int contentHeight = titleHeight + descriptionHeight + (both ? GAP : 0);

        int contentWidth = Math.max(1, Math.max(widest(font, titleLines), widest(font, descriptionLines)));

        int panelWidth = contentWidth + PADDING * 2;
        int panelHeight = contentHeight + PADDING * 2;

        int top = Math.max(0, QuestHudConfig.offsetTop());
        if (top + panelHeight > screenHeight) {
            top = Math.max(0, screenHeight - panelHeight);
        }

        // --- положение с учётом анимации --------------------------------------
        int restLeft = Math.max(0, screenWidth - QuestHudConfig.offsetRight() - panelWidth);
        int hiddenLeft = screenWidth + 2; // панель вместе с рамкой целиком за краем экрана
        float eased = slide * slide * (3f - 2f * slide); // smoothstep: мягкий старт и мягкая остановка
        int left = Math.round(hiddenLeft + (restLeft - hiddenLeft) * eased);

        // --- подложка --------------------------------------------------------
        int opacity = QuestHudConfig.backgroundOpacity();
        if (opacity > 0) {
            int border = Math.min(255, opacity + 48) << 24;
            graphics.fill(left - 1, top - 1, left + panelWidth + 1, top + panelHeight + 1, border);
            graphics.fill(left, top, left + panelWidth, top + panelHeight, opacity << 24);
        }

        // --- текст -----------------------------------------------------------
        int textX = left + PADDING;
        int textY = top + PADDING;

        if (!titleLines.isEmpty()) {
            drawLines(graphics, font, titleLines, textX, textY, COLOR_TITLE);
            textY += titleHeight + GAP;
        }
        if (!descriptionLines.isEmpty()) {
            drawLines(graphics, font, descriptionLines, textX, textY, COLOR_DESCRIPTION);
        }
    }

    private static List<FormattedCharSequence> split(Font font, String rawText, int maxWidth) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        Component component = QuestHudText.parse(rawText);
        return font.split(component, maxWidth);
    }

    private static int widest(Font font, List<FormattedCharSequence> lines) {
        int width = 0;
        for (FormattedCharSequence line : lines) {
            width = Math.max(width, font.width(line));
        }
        return width;
    }

    private static void drawLines(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines,
                                  int x, int y, int color) {
        int lineY = y;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x, lineY, color, true);
            lineY += font.lineHeight;
        }
    }
}
