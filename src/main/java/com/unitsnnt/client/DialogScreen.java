package com.unitsnnt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Основа диалогов поверх главного меню: рисует меню под собой, затемняет его и показывает
 * окно по центру (PNG {@code popup.png} или цвет из конфига). Закрытие возвращает меню как было.
 */
public abstract class DialogScreen extends Screen {

    /** Высота диалога над меню: текст и заливка рисуются разными слоями, поэтому окно поднимаем по Z. */
    private static final float DIALOG_Z = 400f;
    private static final int COLOR_BORDER = 0xFF55C27D;

    protected static final int COLOR_TEXT = 0xFFFFFFFF;
    protected static final int COLOR_GRAY = 0xFFB5C4BA;
    protected static final int COLOR_GOLD = 0xFFFFD84A;

    protected final Screen parent;
    protected int dialogX;
    protected int dialogY;
    protected int dialogW;
    protected int dialogH;

    private final List<AbstractWidget> widgets = new ArrayList<>();

    protected DialogScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    protected abstract int preferredWidth();

    protected abstract int preferredHeight();

    /** Создаёт виджеты через {@link #register}. Вызывается при каждом (пере)построении экрана. */
    protected abstract void buildDialog();

    protected abstract void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick);

    protected final <T extends AbstractWidget> T register(T widget) {
        this.addWidget(widget);
        this.widgets.add(widget);
        return widget;
    }

    protected final void renderWidgets(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (AbstractWidget widget : this.widgets) {
            widget.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    protected final void init() {
        this.widgets.clear();
        this.dialogW = Math.min(preferredWidth(), this.width - 16);
        this.dialogH = Math.min(preferredHeight(), this.height - 16);
        this.dialogX = (this.width - this.dialogW) / 2;
        this.dialogY = (this.height - this.dialogH) / 2;
        buildDialog();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.parent.render(graphics, -1, -1, partialTick);

        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, DIALOG_Z);

        graphics.fill(0, 0, this.width, this.height, 0x90000000);
        graphics.fill(this.dialogX - 1, this.dialogY - 1, this.dialogX + this.dialogW + 1,
                this.dialogY + this.dialogH + 1, COLOR_BORDER);
        if (!GuiAssets.draw(graphics, GuiAssets.Element.POPUP, this.dialogX, this.dialogY,
                this.dialogW, this.dialogH)) {
            graphics.fill(this.dialogX, this.dialogY, this.dialogX + this.dialogW, this.dialogY + this.dialogH,
                    QuestHudConfig.popupBackgroundColor());
        }

        renderContent(graphics, mouseX, mouseY, partialTick);

        graphics.pose().popPose();
    }

    @Override
    public void resize(Minecraft minecraft, int width, int height) {
        this.parent.resize(minecraft, width, height);
        super.resize(minecraft, width, height);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Разбор числа из поля, где разрешены только цифры; 0 для пустого поля. */
    protected static long parseNumber(String text) {
        try {
            return text.isBlank() ? 0L : Long.parseLong(text.trim());
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }
}
