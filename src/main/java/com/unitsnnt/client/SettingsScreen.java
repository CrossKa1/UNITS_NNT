package com.unitsnnt.client;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Настройки игрока: видимость валюты для других и показ уведомлений. «Выйти» возвращает в профиль.
 */
public final class SettingsScreen extends DialogScreen {

    private StyledButton currencyButton;
    private StyledButton notificationsButton;
    private long lockUntil;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Настройки"), parent);
    }

    @Override
    protected int preferredWidth() {
        return 240;
    }

    @Override
    protected int preferredHeight() {
        return 150;
    }

    @Override
    protected void buildDialog() {
        int left = this.dialogX + 12;
        int width = this.dialogW - 24;

        this.currencyButton = register(new StyledButton(left, this.dialogY + 26, width, 20, Component.empty(),
                button -> toggle(0, !ClientData.currencyHidden()),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.notificationsButton = register(new StyledButton(left, this.dialogY + 50, width, 20, Component.empty(),
                button -> toggle(1, !ClientData.notificationsHidden()),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left, this.dialogY + 74, width, 20, Component.literal("Расположение уведомлений"),
                button -> this.minecraft.setScreen(new ToastPositionScreen(this)),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left, this.dialogY + this.dialogH - 26, width, 20, Component.literal("Выйти"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private void toggle(int which, boolean value) {
        long now = System.currentTimeMillis();
        if (now < this.lockUntil) {
            return;
        }
        this.lockUntil = now + 250L;
        QuestNetwork.CHANNEL.sendToServer(new Packets.SettingPacket(which, value));
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(this.font, this.title.getString(), this.dialogX + this.dialogW / 2,
                this.dialogY + 8, COLOR_TEXT);
        // Подписи берутся из данных сервера, поэтому кнопки показывают реальное состояние.
        this.currencyButton.setMessage(Component.literal(
                "Валюта: " + (ClientData.currencyHidden() ? "Скрыта" : "Видна")));
        this.notificationsButton.setMessage(Component.literal(
                "Уведомления: " + (ClientData.notificationsHidden() ? "Скрыты" : "Показаны")));
        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }
}
