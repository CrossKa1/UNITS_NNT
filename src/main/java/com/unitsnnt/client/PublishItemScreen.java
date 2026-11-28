package com.unitsnnt.client;

import com.unitsnnt.network.PublishShopItemPacket;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.shop.ShopListing;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

/**
 * Диалог креатива «Новый товар»: предмет (выбирается из инвентаря), цена за штуку и описание.
 * Кнопка «Опубликовать» отправляет запрос на сервер, который проверяет режим игры.
 */
public final class PublishItemScreen extends DialogScreen {

    private ItemStack picked = ItemStack.EMPTY;
    private boolean picking;

    private EditBox priceBox;
    private EditBox descriptionBox;
    private StyledButton cancelButton;
    private StyledButton publishButton;
    private StyledButton backButton;

    private String savedPrice = "";
    private String savedDescription = "";

    public PublishItemScreen(Screen parent) {
        super(Component.literal("Новый товар"), parent);
    }

    @Override
    protected int preferredWidth() {
        return 250;
    }

    @Override
    protected int preferredHeight() {
        return 150;
    }

    @Override
    protected void buildDialog() {
        if (this.priceBox != null) {
            this.savedPrice = this.priceBox.getValue();
            this.savedDescription = this.descriptionBox.getValue();
        }

        int left = this.dialogX + 12;
        int fieldW = this.dialogW - 24;

        this.priceBox = register(new EditBox(this.font, left, this.dialogY + 68, fieldW, 16, Component.literal("Цена")));
        this.priceBox.setMaxLength(10);
        this.priceBox.setFilter(text -> text.matches("\\d*"));
        this.priceBox.setHint(Component.literal("Например: 100"));
        this.priceBox.setValue(this.savedPrice);

        this.descriptionBox = register(new EditBox(this.font, left, this.dialogY + 98, fieldW, 16,
                Component.literal("Описание")));
        this.descriptionBox.setMaxLength(ShopListing.MAX_DESCRIPTION_LENGTH);
        this.descriptionBox.setHint(Component.literal("Что это за предмет"));
        this.descriptionBox.setValue(this.savedDescription);

        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        this.cancelButton = register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.publishButton = register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20,
                Component.literal("Опубликовать"), button -> publish(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.backButton = register(new StyledButton(this.dialogX + (this.dialogW - buttonW) / 2, buttonY, buttonW, 20,
                Component.literal("Назад"), button -> this.picking = false,
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private int slotX() {
        return this.dialogX + 12;
    }

    private int slotY() {
        return this.dialogY + 34;
    }

    private int pickerX() {
        return this.dialogX + (this.dialogW - ItemPicker.WIDTH) / 2;
    }

    private int pickerY() {
        return this.dialogY + 26;
    }

    private void publish() {
        long price = parseNumber(this.priceBox.getValue());
        if (this.picked.isEmpty()) {
            ClientData.showMessage("Выберите предмет.", false);
            return;
        }
        if (price < 1) {
            ClientData.showMessage("Введите цену.", false);
            return;
        }
        QuestNetwork.CHANNEL.sendToServer(
                new PublishShopItemPacket(this.picked, price, this.descriptionBox.getValue().trim()));
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean pick = this.picking;
        this.priceBox.setVisible(!pick);
        this.descriptionBox.setVisible(!pick);
        this.cancelButton.visible = !pick;
        this.publishButton.visible = !pick;
        this.backButton.visible = pick;

        int center = this.dialogX + this.dialogW / 2;
        graphics.drawCenteredString(this.font, pick ? "Выберите предмет из инвентаря" : this.title.getString(),
                center, this.dialogY + 8, COLOR_TEXT);

        ItemStack hovered = ItemStack.EMPTY;
        if (pick) {
            hovered = ItemPicker.render(graphics, this.font, pickerX(), pickerY(), mouseX, mouseY);
        } else {
            int left = this.dialogX + 12;
            graphics.drawString(this.font, "Предмет", left, this.dialogY + 24, COLOR_GRAY, true);
            ItemPicker.drawSlot(graphics, slotX(), slotY());
            if (this.picked.isEmpty()) {
                graphics.drawString(this.font, "Нажмите на слот, чтобы выбрать", slotX() + ItemPicker.SLOT + 6,
                        slotY() + 5, COLOR_GRAY, true);
            } else {
                graphics.renderItem(this.picked, slotX() + 1, slotY() + 1);
                graphics.drawString(this.font, this.font.plainSubstrByWidth(this.picked.getHoverName().getString(),
                        this.dialogW - 24 - ItemPicker.SLOT - 6), slotX() + ItemPicker.SLOT + 6,
                        slotY() + 5, COLOR_TEXT, true);
            }
            graphics.drawString(this.font, "Цена за 1 шт.", left, this.dialogY + 58, COLOR_GRAY, true);
            graphics.drawString(this.font, "Описание", left, this.dialogY + 88, COLOR_GRAY, true);
        }

        renderWidgets(graphics, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) {
            graphics.renderTooltip(this.font, hovered, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (this.picking) {
            ItemStack stack = ItemPicker.pick(pickerX(), pickerY(), mouseX, mouseY);
            if (!stack.isEmpty()) {
                this.picked = stack;
                this.picking = false;
            }
            return true;
        }
        boolean onSlot = mouseX >= slotX() && mouseX < slotX() + ItemPicker.SLOT
                && mouseY >= slotY() && mouseY < slotY() + ItemPicker.SLOT;
        if (onSlot) {
            if (button == 1) {
                this.picked = ItemStack.EMPTY;
            } else {
                this.picking = true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 && this.picking) { // Escape в режиме выбора возвращает к полям
            this.picking = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
