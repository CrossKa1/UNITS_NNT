package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;

import java.util.Random;

/**
 * Анимированный фон меню: отдельные цвета плавно становятся ярче и возвращаются к исходному.
 * Рисуется под всем остальным, очень слабо (пульсирующие «огоньки» и свечение рамки), поэтому
 * не отвлекает. Включается в конфиге (animateBackground). Для серой палитры цвета серые.
 */
public final class BackgroundFx {

    private static final int SPOTS = 16;
    private static final float[] FX = new float[SPOTS];
    private static final float[] FY = new float[SPOTS];
    private static final int[] SIZE = new int[SPOTS];
    private static final float[] PHASE = new float[SPOTS];
    private static final float[] SPEED = new float[SPOTS];

    static {
        Random random = new Random(20241127L);
        for (int index = 0; index < SPOTS; index++) {
            FX[index] = 0.04f + random.nextFloat() * 0.88f;
            FY[index] = 0.04f + random.nextFloat() * 0.88f;
            SIZE[index] = 3 + random.nextInt(5);
            PHASE[index] = random.nextFloat() * 6.2832f;
            SPEED[index] = 0.0007f + random.nextFloat() * 0.0012f; // радиан в миллисекунду
        }
    }

    private BackgroundFx() {
    }

    public static void render(GuiGraphics graphics, int x, int y, int width, int height, boolean gray) {
        if (!QuestHudConfig.animateBackground()) {
            return;
        }
        long now = System.currentTimeMillis();
        int rgb = gray ? 0xC8C8C8 : 0x55C27D;

        for (int index = 0; index < SPOTS; index++) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(now * SPEED[index] + PHASE[index]);
            int alpha = (int) (pulse * pulse * 0x34);
            if (alpha < 2) {
                continue;
            }
            int px = x + (int) (FX[index] * (width - SIZE[index]));
            int py = y + (int) (FY[index] * (height - SIZE[index]));
            graphics.fill(px, py, px + SIZE[index], py + SIZE[index], (alpha << 24) | rgb);
        }

        // Свечение рамки: верх и низ «дышат» в противофазе.
        float top = 0.5f + 0.5f * (float) Math.sin(now * 0.0011f);
        float bottom = 0.5f + 0.5f * (float) Math.sin(now * 0.0011f + 3.1416f);
        graphics.fill(x + 2, y + 2, x + width - 2, y + 4, ((int) (top * 0x30) << 24) | rgb);
        graphics.fill(x + 2, y + height - 4, x + width - 2, y + height - 2, ((int) (bottom * 0x30) << 24) | rgb);
    }
}
