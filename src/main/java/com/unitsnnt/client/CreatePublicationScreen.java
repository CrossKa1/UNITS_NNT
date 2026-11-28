package com.unitsnnt.client;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.social.Publication;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Создание публикации («Газета») или уведомления: иконка из инвентаря, название, текст.
 * Кнопки «Создать» и «Отменить». Для уведомлений сервер дополнительно требует креатив.
 */
public final class CreatePublicationScreen extends DialogScreen {

    private final int type;
    private ItemStack icon = ItemStack.EMPTY;
    private boolean picking;

    private EditBox titleBox;
    private MultiLineEditBox textBox;
    private StyledButton cancelButton;
    private StyledButton createButton;
    private StyledButton backButton;
    private String savedTitle = "";
    private String savedText = "";

    public CreatePublicationScreen(Screen parent, int type) {
        super(Component.literal(type == Publication.TYPE_NOTICE ? "Новое уведомление" : "Новая публикация"), parent);
        this.type = type;
    }

    @Override
    protected int preferredWidth() {
        return 290;
    }

    @Override
    protected int preferredHeight() {
        return 204;
    }

    @Override
    protected void buildDialog() {
        if (this.titleBox != null) {
            this.savedTitle = this.titleBox.getValue();
            this.savedText = this.textBox.getValue();
        }
        int left = this.dialogX + 12;
        int fieldW = this.dialogW - 24;

        this.titleBox = register(new EditBox(this.font, left + ItemPicker.SLOT + 6, this.dialogY + 35,
                fieldW - ItemPicker.SLOT - 6, 16, Component.literal("Название")));
        this.titleBox.setMaxLength(Publication.MAX_TITLE);
        this.titleBox.setHint(Component.literal("Название (видно в списке)"));
        this.titleBox.setValue(this.savedTitle);

        int textTop = this.dialogY + 70;
        this.textBox = register(new MultiLineEditBox(this.font, left, textTop, fieldW,
                this.dialogY + this.dialogH - 34 - textTop, Component.literal("Текст публикации"), Component.empty()));
        this.textBox.setCharacterLimit(Publication.MAX_TEXT);
        this.textBox.setValue(this.savedText);

        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        this.cancelButton = register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Отменить"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.createButton = register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20,
                Component.literal("Создать"), button -> create(),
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

    private void create() {
        String title = this.titleBox.getValue().trim();
        String text = this.textBox.getValue().trim();
        if (title.isEmpty() || text.isEmpty()) {
            ClientData.showMessage("Введите название и текст.", false);
            return;
        }
        String iconId = "";
        if (!this.icon.isEmpty()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(this.icon.getItem());
            iconId = key == null ? "" : key.toString();
        }
        QuestNetwork.CHANNEL.sendToServer(new Packets.CreatePublicationPacket(this.type, iconId, title, text));
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean pick = this.picking;
        this.titleBox.setVisible(!pick);
        this.textBox.visible = !pick;
        this.cancelButton.visible = !pick;
        this.createButton.visible = !pick;
        this.backButton.visible = pick;

        graphics.drawCenteredString(this.font, pick ? "Выберите иконку из инвентаря" : this.title.getString(),
                this.dialogX + this.dialogW / 2, this.dialogY + 8, COLOR_TEXT);

        ItemStack hovered = ItemStack.EMPTY;
        if (pick) {
            hovered = ItemPicker.render(graphics, this.font, pickerX(), pickerY(), mouseX, mouseY);
        } else {
            int left = this.dialogX + 12;
            graphics.drawString(this.font, "Иконка и название", left, this.dialogY + 24, COLOR_GRAY, true);
            ItemPicker.drawSlot(graphics, slotX(), slotY());
            if (!this.icon.isEmpty()) {
                graphics.renderItem(this.icon, slotX() + 1, slotY() + 1);
            }
            graphics.drawString(this.font, "Текст", left, this.dialogY + 58, COLOR_GRAY, true);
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
                this.icon = stack;
                this.picking = false;
            }
            return true;
        }
        boolean onSlot = mouseX >= slotX() && mouseX < slotX() + ItemPicker.SLOT
                && mouseY >= slotY() && mouseY < slotY() + ItemPicker.SLOT;
        if (onSlot) {
            if (button == 1) {
                this.icon = ItemStack.EMPTY;
            } else {
                this.picking = true;
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 && this.picking) {
            this.picking = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
