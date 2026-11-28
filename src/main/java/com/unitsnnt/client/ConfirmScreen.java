package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Мини-меню подтверждения с кнопками «Да» и «Нет» (удаление уведомления).
 */
public final class ConfirmScreen extends DialogScreen {

    private final String question;
    private final Runnable onYes;

    public ConfirmScreen(Screen parent, String question, Runnable onYes) {
        super(Component.literal(question), parent);
        this.question = question;
        this.onYes = onYes;
    }

    @Override
    protected int preferredWidth() {
        return 220;
    }

    @Override
    protected int preferredHeight() {
        return 70;
    }

    @Override
    protected void buildDialog() {
        int left = this.dialogX + 12;
        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Да"), button -> {
            this.onYes.run();
            this.minecraft.setScreen(this.parent);
        }, GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20, Component.literal("Нет"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(this.font, this.question, this.dialogX + this.dialogW / 2, this.dialogY + 14, COLOR_TEXT);
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }
}
