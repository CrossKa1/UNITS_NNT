package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Random;

/**
 * Стартовый экран перед хабом: по центру кнопка «Войти в систему».
 *
 * <ul>
 *   <li>Активный профиль: плавная (до 0,9 с) загрузка — горизонтальная шкала, которая заполняется быстро,
 *       но рывками, затем открывается хаб.</li>
 *   <li>Профиль «Деактивирован»: вся палитра серая, а по нажатию поверх всего резко появляется
 *       красная надпись «ОШИБКА» крупным шрифтом Minecraft.</li>
 * </ul>
 */
public final class StartScreen extends Screen {

    private enum State {
        IDLE,
        LOADING,
        ERROR
    }

    private static final long LOADING_MILLIS = 900L;
    private static final long ERROR_MILLIS = 1800L;
    private static final long ERROR_FADE_START = 1500L;
    private static final float ERROR_TEXT_SCALE = 5f;
    private static final int BAR_WIDTH = 160;
    private static final int BAR_HEIGHT = 10;

    private State state = State.IDLE;
    private long stateStart;
    private float[] keyTimes = new float[0];
    private float[] keyValues = new float[0];

    private StyledButton enterButton;
    private int windowX;
    private int windowY;
    private int windowW;
    private int windowH;

    public StartScreen() {
        super(Component.literal("Вход в систему"));
    }

    @Override
    protected void init() {
        this.windowW = Math.min(GuiAssets.BASE_WINDOW_WIDTH, this.width - 16);
        this.windowH = Math.min(GuiAssets.BASE_WINDOW_HEIGHT, this.height - 16);
        this.windowX = GuiUtil.windowLeft(this.width, this.windowW);
        this.windowY = (this.height - this.windowH) / 2;
        GuiAssets.refresh();

        boolean gray = ClientData.deactivated();
        this.enterButton = this.addRenderableWidget(new StyledButton(centerX() - 80, centerY() - 14, 160, 28,
                Component.literal("Войти в систему"), button -> onEnter(),
                gray ? GuiAssets.Element.BUTTON_GRAY : GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private int centerX() {
        return this.windowX + this.windowW / 2;
    }

    private int centerY() {
        return this.windowY + this.windowH / 2;
    }

    // ------------------------------------------------------------------ состояния

    private void onEnter() {
        if (this.state == State.LOADING) {
            return;
        }
        this.stateStart = System.currentTimeMillis();
        if (ClientData.deactivated()) {
            this.state = State.ERROR;
        } else {
            this.state = State.LOADING;
            buildJerkyProfile();
        }
    }

    /**
     * Рывки шкалы: 5-7 скачков в случайные моменты. Между скачками значение стоит на месте,
     * поэтому шкала заполняется быстро, но неравномерно.
     */
    private void buildJerkyProfile() {
        Random random = new Random();
        int steps = 5 + random.nextInt(3);
        this.keyTimes = new float[steps];
        this.keyValues = new float[steps];
        float time = 0f;
        float value = 0f;
        for (int index = 0; index < steps; index++) {
            time += (0.5f + random.nextFloat());
            value += (0.4f + random.nextFloat() * 1.2f);
            this.keyTimes[index] = time;
            this.keyValues[index] = value;
        }
        for (int index = 0; index < steps; index++) {
            this.keyTimes[index] = 0.10f + this.keyTimes[index] / time * 0.82f; // последний скачок на 92% времени
            this.keyValues[index] = this.keyValues[index] / value;
        }
    }

    /** Прогресс шкалы (0..1) для доли времени {@code t} (0..1). */
    private float progressAt(float t) {
        final float jump = 0.05f; // длительность одного скачка в долях общего времени
        float previous = 0f;
        for (int index = 0; index < this.keyTimes.length; index++) {
            float end = this.keyTimes[index];
            float start = end - jump;
            if (t < start) {
                return previous;
            }
            if (t < end) {
                float local = (t - start) / jump;
                local = local * local * (3f - 2f * local);
                return previous + (this.keyValues[index] - previous) * local;
            }
            previous = this.keyValues[index];
        }
        return 1f;
    }

    // ------------------------------------------------------------------ отрисовка

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        boolean gray = ClientData.deactivated();

        graphics.fill(this.windowX - 1, this.windowY - 1, this.windowX + this.windowW + 1,
                this.windowY + this.windowH + 1, gray ? 0xFF8A8A8A : 0xFF2E8B4F);
        if (!GuiAssets.draw(graphics, gray ? GuiAssets.Element.WINDOW_GRAY : GuiAssets.Element.WINDOW,
                this.windowX, this.windowY, this.windowW, this.windowH)) {
            graphics.fill(this.windowX, this.windowY, this.windowX + this.windowW, this.windowY + this.windowH,
                    gray ? 0xFF3A3A3A : QuestHudConfig.mainBackgroundColor());
        }
        BackgroundFx.render(graphics, this.windowX, this.windowY, this.windowW, this.windowH, gray);

        // Модель игрока всегда в правом нижнем углу экрана, позади окна.
        GuiUtil.drawPlayerModel(graphics, this.width - GuiUtil.MODEL_COLUMN / 2 - 6, this.height - 8, 34, mouseX, mouseY);

        long now = System.currentTimeMillis();
        long age = now - this.stateStart;

        if (this.state == State.LOADING) {
            if (age >= LOADING_MILLIS) {
                this.minecraft.setScreen(new MainMenuScreen());
                return;
            }
            drawLoading(graphics, progressAt(age / (float) LOADING_MILLIS));
        } else {
            this.enterButton.render(graphics, mouseX, mouseY, partialTick);
        }

        if (this.state == State.ERROR) {
            if (age > ERROR_MILLIS) {
                this.state = State.IDLE;
            } else {
                drawError(graphics, age);
            }
        }
    }

    private void drawLoading(GuiGraphics graphics, float progress) {
        int x = centerX() - BAR_WIDTH / 2;
        int y = centerY() - BAR_HEIGHT / 2;
        if (!GuiAssets.draw(graphics, GuiAssets.Element.LOADING_BAR, x, y, BAR_WIDTH, BAR_HEIGHT)) {
            graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, 0xFF2E8B4F);
            graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xFF082E17);
        }
        if (!GuiAssets.drawPartial(graphics, GuiAssets.Element.LOADING_FILL, x, y, BAR_WIDTH, BAR_HEIGHT, progress)) {
            int fillWidth = Math.round(BAR_WIDTH * progress);
            if (fillWidth > 0) {
                graphics.fill(x, y, x + fillWidth, y + BAR_HEIGHT, 0xFF000000);
                graphics.fill(x + 1, y + 1, x + Math.max(1, fillWidth - 1), y + BAR_HEIGHT - 1, 0xFF78E2A0);
            }
        }
    }

    /** «ОШИБКА»: резкое появление (быстрый рост с отскоком и дрожь), затем плавное исчезновение. */
    private void drawError(GuiGraphics graphics, long age) {
        float alpha = age > ERROR_FADE_START ? 1f - (age - ERROR_FADE_START) / (float) (ERROR_MILLIS - ERROR_FADE_START) : 1f;
        int alphaByte = Math.max(0, Math.min(255, (int) (alpha * 255)));
        if (alphaByte < 8) {
            return;
        }

        float pop;
        if (age < 70) {
            float t = age / 70f;
            pop = 1.5f * (1f - (1f - t) * (1f - t));          // 0 -> 1.5 быстро
        } else if (age < 170) {
            pop = 1.5f - 0.5f * ((age - 70) / 100f);          // 1.5 -> 1.0
        } else {
            pop = 1f;
        }
        float shake = age < 260 ? (float) Math.sin(age * 0.9) * 5f * (1f - age / 260f) : 0f;

        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, 500f); // поверх всего
        graphics.fill(this.windowX, this.windowY, this.windowX + this.windowW, this.windowY + this.windowH,
                ((int) (alphaByte * 0.4f) << 24));

        String text = "ОШИБКА";
        graphics.pose().translate(centerX() + shake, centerY(), 0f);
        graphics.pose().scale(ERROR_TEXT_SCALE * pop, ERROR_TEXT_SCALE * pop, 1f);
        graphics.drawString(this.font, text, -this.font.width(text) / 2, -this.font.lineHeight / 2,
                (alphaByte << 24) | 0xFF3030, true);
        graphics.pose().popPose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
