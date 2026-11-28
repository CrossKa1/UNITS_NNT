package com.unitsnnt.client;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * «Настроить лидеры» (OP или креатив): ник игрока и одно из 6 действий.
 */
public final class LeaderAdminScreen extends DialogScreen {

    private static final String[] ACTIONS = {
            "Создать", "Удалить", "Деактивировать", "Активировать", "Скрыть", "Показать"
    };
    private static final String[] HINTS = {
            "Создать профиль в лидерборде вручную",
            "Полностью удалить профиль (сброс данных)",
            "Серый ник, вниз списка, без переводов",
            "Снять деактивацию",
            "Убрать из лидерборда без сброса данных",
            "Вернуть скрытого игрока в список"
    };

    private int selected;
    private EditBox nameBox;
    private String savedName = "";
    private final StyledButton[] actionButtons = new StyledButton[ACTIONS.length];

    public LeaderAdminScreen(Screen parent) {
        super(Component.literal("Настроить лидеры"), parent);
    }

    @Override
    protected int preferredWidth() {
        return 260;
    }

    @Override
    protected int preferredHeight() {
        return 176;
    }

    @Override
    protected void buildDialog() {
        if (this.nameBox != null) {
            this.savedName = this.nameBox.getValue();
        }
        int left = this.dialogX + 12;
        int fieldW = this.dialogW - 24;

        this.nameBox = register(new EditBox(this.font, left, this.dialogY + 34, fieldW, 16, Component.literal("Ник")));
        this.nameBox.setMaxLength(16);
        this.nameBox.setHint(Component.literal("Ник игрока"));
        this.nameBox.setValue(this.savedName);

        int buttonW = (fieldW - 4) / 2;
        for (int index = 0; index < ACTIONS.length; index++) {
            final int action = index;
            int x = left + (index % 2) * (buttonW + 4);
            int y = this.dialogY + 58 + (index / 2) * 22;
            // Выбранное действие показываем «выбранной вкладкой» (кнопка неактивна).
            this.actionButtons[index] = register(new StyledButton(x, y, buttonW, 18, Component.literal(ACTIONS[index]),
                    button -> this.selected = action, GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        }

        int buttonY = this.dialogY + this.dialogH - 26;
        int half = (fieldW - 4) / 2;
        register(new StyledButton(left, buttonY, half, 20, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left + half + 4, buttonY, half, 20, Component.literal("Применить"),
                button -> apply(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private void apply() {
        String name = this.nameBox.getValue().trim();
        if (name.isEmpty()) {
            ClientData.showMessage("Введите ник игрока.", false);
            return;
        }
        QuestNetwork.CHANNEL.sendToServer(new Packets.LeaderAdminPacket(name, this.selected));
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(this.font, this.title.getString(), this.dialogX + this.dialogW / 2,
                this.dialogY + 8, COLOR_TEXT);
        graphics.drawString(this.font, "Ник игрока", this.dialogX + 12, this.dialogY + 24, COLOR_GRAY, true);

        for (int index = 0; index < this.actionButtons.length; index++) {
            this.actionButtons[index].active = this.selected != index;
        }
        graphics.drawString(this.font, this.font.plainSubstrByWidth(HINTS[this.selected], this.dialogW - 24),
                this.dialogX + 12, this.dialogY + 58 + 3 * 22 + 2, COLOR_GOLD, true);

        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }
}
