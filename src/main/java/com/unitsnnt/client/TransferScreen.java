package com.unitsnnt.client;

import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.network.TransferPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Перевод валюты. Открывается из профиля игрока: ник получателя подставлен автоматически,
 * вводится только сумма.
 */
public final class TransferScreen extends DialogScreen {

    private final String recipient;
    private EditBox amountBox;
    private String savedAmount = "";

    public TransferScreen(Screen parent, String recipient) {
        super(Component.literal("Перевод валюты"), parent);
        this.recipient = recipient;
    }

    @Override
    protected int preferredWidth() {
        return 250;
    }

    @Override
    protected int preferredHeight() {
        return 120;
    }

    @Override
    protected void buildDialog() {
        if (this.amountBox != null) {
            this.savedAmount = this.amountBox.getValue();
        }
        int left = this.dialogX + 12;

        this.amountBox = register(new EditBox(this.font, left, this.dialogY + 52, this.dialogW - 24, 16,
                Component.literal("Сумма")));
        this.amountBox.setMaxLength(12);
        this.amountBox.setFilter(text -> text.matches("\\d*"));
        this.amountBox.setValue(this.savedAmount);

        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20, Component.literal("Перевести"),
                button -> send(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));

        this.setFocused(this.amountBox);
        this.amountBox.setFocused(true);
    }

    private void send() {
        long amount = parseNumber(this.amountBox.getValue());
        if (amount <= 0) {
            ClientData.showMessage("Введите сумму.", false);
            return;
        }
        QuestNetwork.CHANNEL.sendToServer(new TransferPacket(this.recipient, amount));
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int left = this.dialogX + 12;
        graphics.drawCenteredString(this.font, this.title.getString(), this.dialogX + this.dialogW / 2,
                this.dialogY + 8, COLOR_TEXT);
        graphics.drawString(this.font, "Получатель:", left, this.dialogY + 24, COLOR_GRAY, true);
        graphics.drawString(this.font, this.recipient, left + this.font.width("Получатель:") + 5,
                this.dialogY + 24, COLOR_GOLD, true);
        graphics.drawString(this.font, "Сумма", left, this.dialogY + 42, COLOR_GRAY, true);

        String label = "Ваш баланс:";
        int infoY = this.dialogY + 76;
        graphics.drawString(this.font, label, left, infoY, COLOR_GRAY, true);
        int iconX = left + this.font.width(label) + 5;
        GuiUtil.drawCurrencyIcon(graphics, iconX, infoY - 1, 10);
        graphics.drawString(this.font, Long.toString(ClientData.balance()), iconX + 14, infoY, COLOR_GOLD, true);

        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) { // Enter
            send();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
