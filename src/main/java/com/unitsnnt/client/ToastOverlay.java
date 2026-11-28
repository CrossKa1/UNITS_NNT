package com.unitsnnt.client;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Всплывающее оповещение (новое уведомление, новый основной квест): выезжает с ближнего края экрана,
 * висит несколько секунд и уезжает. Положение настраивается перетаскиванием
 * (профиль → Настройки → Расположение уведомлений) и хранится в клиентском конфиге.
 */
@Mod.EventBusSubscriber(modid = UnitsNntMod.MOD_ID, value = Dist.CLIENT)
public final class ToastOverlay {

    private record Toast(String icon, String title, String text) {
    }

    public static final int WIDTH = 170;

    private static final long SLIDE_MILLIS = 400L;
    private static final long STAY_MILLIS = 5000L;
    private static final int MAX_QUEUE = 5;
    private static final int PADDING = 5;

    private static final Deque<Toast> QUEUE = new ArrayDeque<>();
    private static Toast current;
    private static long startedMillis;

    private ToastOverlay() {
    }

    public static void enqueue(String icon, String title, String text) {
        if (QUEUE.size() < MAX_QUEUE) {
            QUEUE.add(new Toast(icon, title, text));
        }
    }

    public static void reset() {
        QUEUE.clear();
        current = null;
    }

    /** Высота панели для данного текста. */
    public static int height(Font font, String text) {
        int shownLines = Math.min(2, font.split(Component.literal(text), WIDTH - PADDING * 2 - 22).size());
        return Math.max(26, PADDING * 2 + font.lineHeight + shownLines * font.lineHeight + 2);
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

        long now = System.currentTimeMillis();
        if (current == null) {
            current = QUEUE.poll();
            startedMillis = now;
        }
        if (current == null) {
            return;
        }
        long age = now - startedMillis;
        if (age >= SLIDE_MILLIS * 2 + STAY_MILLIS) {
            current = null;
            return;
        }

        float slide;
        if (age < SLIDE_MILLIS) {
            slide = age / (float) SLIDE_MILLIS;
        } else if (age > SLIDE_MILLIS + STAY_MILLIS) {
            slide = 1f - (age - SLIDE_MILLIS - STAY_MILLIS) / (float) SLIDE_MILLIS;
        } else {
            slide = 1f;
        }
        slide = Mth.clamp(slide, 0f, 1f);
        float eased = slide * slide * (3f - 2f * slide);

        int screenWidth = event.getWindow().getGuiScaledWidth();
        int screenHeight = event.getWindow().getGuiScaledHeight();
        int height = height(minecraft.font, current.text());

        double fractionX = QuestHudConfig.toastX();
        int restLeft = (int) Math.round(fractionX * Math.max(0, screenWidth - WIDTH));
        int restTop = (int) Math.round(QuestHudConfig.toastY() * Math.max(0, screenHeight - height));
        // Выезжает с того края, к которому ближе настроенное положение.
        int hiddenLeft = fractionX >= 0.5 ? screenWidth + 2 : -WIDTH - 2;
        int left = Math.round(hiddenLeft + (restLeft - hiddenLeft) * eased);

        drawPanel(event.getGuiGraphics(), minecraft.font, current.icon(), current.title(), current.text(), left, restTop);
    }

    /** Рисует панель уведомления (используется и редактором расположения). */
    public static void drawPanel(GuiGraphics graphics, Font font, String icon, String title, String text,
                                 int left, int top) {
        List<FormattedCharSequence> textLines = font.split(Component.literal(text), WIDTH - PADDING * 2 - 22);
        int shownLines = Math.min(2, textLines.size());
        int height = height(font, text);

        if (!GuiAssets.draw(graphics, GuiAssets.Element.POST_CARD, left, top, WIDTH, height)) {
            graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + height + 1, 0xFF3CA078);
            graphics.fill(left, top, left + WIDTH, top + height, 0xF012503A);
        }

        Item item = GuiUtil.resolveItem(icon);
        graphics.renderItem(new ItemStack(item != null ? item : Items.BELL), left + PADDING, top + (height - 16) / 2);

        int textX = left + PADDING + 22;
        graphics.drawString(font, font.plainSubstrByWidth(title, WIDTH - PADDING * 2 - 22),
                textX, top + PADDING, 0xFFFFD84A, true);
        for (int index = 0; index < shownLines; index++) {
            graphics.drawString(font, textLines.get(index), textX,
                    top + PADDING + font.lineHeight + 2 + index * font.lineHeight, 0xFFD0D0D0, true);
        }
    }
}
