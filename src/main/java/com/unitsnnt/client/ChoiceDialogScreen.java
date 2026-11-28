package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.function.IntConsumer;

/**
 * Диалог «выберите из списка»: каждый пункт — кнопка своим цветом (список должностей).
 */
public final class ChoiceDialogScreen extends DialogScreen {

    private final String prompt;
    private final String[] labels;
    private final int[] colors;
    private final IntConsumer onChoose;

    public ChoiceDialogScreen(Screen parent, String prompt, String[] labels, int[] colors, IntConsumer onChoose) {
        super(Component.literal(prompt), parent);
        this.prompt = prompt;
        this.labels = labels;
        this.colors = colors;
        this.onChoose = onChoose;
    }

    @Override
    protected int preferredWidth() {
        return 200;
    }

    @Override
    protected int preferredHeight() {
        return 56 + this.labels.length * 22;
    }

    @Override
    protected void buildDialog() {
        int left = this.dialogX + 12;
        int width = this.dialogW - 24;
        int y = this.dialogY + 24;
        for (int index = 0; index < this.labels.length; index++) {
            final int choice = index;
            Component label = Component.literal(this.labels[index])
                    .withStyle(Style.EMPTY.withColor(this.colors[index] & 0xFFFFFF));
            register(new StyledButton(left, y, width, 18, label, button -> {
                this.onChoose.accept(choice);
                this.minecraft.setScreen(this.parent);
            }, GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
            y += 22;
        }
        register(new StyledButton(left, y + 2, width, 18, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(this.font, this.prompt, this.dialogX + this.dialogW / 2, this.dialogY + 8, COLOR_TEXT);
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }
}
