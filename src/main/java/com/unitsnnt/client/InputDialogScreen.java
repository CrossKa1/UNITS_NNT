package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Универсальный диалог «введите значение» (репутация, НАИВ). Результат отдаётся в {@code onOk}.
 */
public final class InputDialogScreen extends DialogScreen {

    private final String prompt;
    private final String initial;
    private final int maxLength;
    private final boolean numeric;
    private final Consumer<String> onOk;
    private EditBox box;
    private String saved;

    public InputDialogScreen(Screen parent, String prompt, String initial, int maxLength, boolean numeric,
                             Consumer<String> onOk) {
        super(Component.literal(prompt), parent);
        this.prompt = prompt;
        this.initial = initial;
        this.saved = initial;
        this.maxLength = maxLength;
        this.numeric = numeric;
        this.onOk = onOk;
    }

    @Override
    protected int preferredWidth() {
        return 250;
    }

    @Override
    protected int preferredHeight() {
        return 96;
    }

    @Override
    protected void buildDialog() {
        if (this.box != null) {
            this.saved = this.box.getValue();
        }
        int left = this.dialogX + 12;
        this.box = register(new EditBox(this.font, left, this.dialogY + 28, this.dialogW - 24, 16, Component.literal(this.prompt)));
        this.box.setMaxLength(this.maxLength);
        if (this.numeric) {
            this.box.setFilter(text -> text.matches("\\d*"));
        }
        this.box.setValue(this.saved);

        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20, Component.literal("Готово"),
                button -> confirm(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.setFocused(this.box);
        this.box.setFocused(true);
    }

    private void confirm() {
        this.onOk.accept(this.box.getValue().trim());
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(this.font, this.prompt, this.dialogX + this.dialogW / 2, this.dialogY + 10, COLOR_TEXT);
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
