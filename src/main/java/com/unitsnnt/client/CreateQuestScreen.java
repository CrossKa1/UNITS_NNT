package com.unitsnnt.client;

import com.unitsnnt.network.CreateQuestPacket;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Диалог креатива «Новое задание»: название, описание, предметы и список игроков текстом
 * (в стиле команд Minecraft), награда и иконка (выбирается из инвентаря).
 *
 * <p>Предметы: {@code minecraft:oak_log 16, coal 8} — id и количество через запятую.
 * Кому показывать: пусто или {@code @a} — всем, иначе ники через запятую.</p>
 */
public final class CreateQuestScreen extends DialogScreen {

    private static final int LABEL_STEP = 30;

    private ItemStack icon = ItemStack.EMPTY;
    private boolean picking;
    /** Категория: основной квест (при размещении показывает уведомление) или побочный. */
    private boolean main = true;
    private StyledButton categoryButton;

    private EditBox titleBox;
    private EditBox descriptionBox;
    private EditBox itemsBox;
    private EditBox visibleBox;
    private EditBox rewardBox;
    private StyledButton cancelButton;
    private StyledButton createButton;
    private StyledButton backButton;

    private String savedTitle = "";
    private String savedDescription = "";
    private String savedItems = "";
    private String savedVisible = "";
    private String savedReward = "";

    public CreateQuestScreen(Screen parent) {
        super(Component.literal("Новое задание"), parent);
    }

    @Override
    protected int preferredWidth() {
        return 280;
    }

    @Override
    protected int preferredHeight() {
        return 204;
    }

    @Override
    protected void buildDialog() {
        if (this.titleBox != null) {
            this.savedTitle = this.titleBox.getValue();
            this.savedDescription = this.descriptionBox.getValue();
            this.savedItems = this.itemsBox.getValue();
            this.savedVisible = this.visibleBox.getValue();
            this.savedReward = this.rewardBox.getValue();
        }

        int left = this.dialogX + 12;
        int fieldW = this.dialogW - 24;
        int top = this.dialogY + 22;

        this.titleBox = field(left, top + 10, fieldW, "Название", CreateQuestPacket.MAX_TITLE,
                "Название задания", this.savedTitle);
        this.descriptionBox = field(left, top + LABEL_STEP + 10, fieldW, "Описание", CreateQuestPacket.MAX_DESCRIPTION,
                "Что нужно сделать", this.savedDescription);
        this.itemsBox = field(left, top + LABEL_STEP * 2 + 10, fieldW, "Предметы", CreateQuestPacket.MAX_ITEMS_TEXT,
                "minecraft:oak_log 16, coal 8", this.savedItems);
        this.visibleBox = field(left, top + LABEL_STEP * 3 + 10, fieldW, "Кому", CreateQuestPacket.MAX_VISIBLE_TEXT,
                "Пусто — всем, или ники через запятую", this.savedVisible);

        this.rewardBox = field(left, top + LABEL_STEP * 4 + 10, 90, "Награда", 9, "Валюта", this.savedReward);
        this.rewardBox.setFilter(text -> text.matches("\\d*"));
        this.rewardBox.setValue(this.savedReward);

        this.categoryButton = register(new StyledButton(left + 98, top + LABEL_STEP * 4 + 10, 96, 16, Component.empty(),
                button -> this.main = !this.main, GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));

        int buttonW = (this.dialogW - 24 - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        this.cancelButton = register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Отмена"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.createButton = register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20,
                Component.literal("Создать"), button -> create(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.backButton = register(new StyledButton(this.dialogX + (this.dialogW - buttonW) / 2, buttonY, buttonW, 20,
                Component.literal("Назад"), button -> this.picking = false,
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private EditBox field(int x, int y, int width, String label, int maxLength, String hint, String value) {
        EditBox box = register(new EditBox(this.font, x, y, width, 16, Component.literal(label)));
        box.setMaxLength(maxLength);
        box.setHint(Component.literal(hint));
        box.setValue(value);
        return box;
    }

    private int iconX() {
        return this.dialogX + this.dialogW - 12 - ItemPicker.SLOT;
    }

    private int iconY() {
        return this.dialogY + 22 + LABEL_STEP * 4 + 9;
    }

    private int pickerX() {
        return this.dialogX + (this.dialogW - ItemPicker.WIDTH) / 2;
    }

    private int pickerY() {
        return this.dialogY + 26;
    }

    private void create() {
        String title = this.titleBox.getValue().trim();
        if (title.isEmpty()) {
            ClientData.showMessage("Введите название задания.", false);
            return;
        }
        String iconId = "";
        if (!this.icon.isEmpty()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(this.icon.getItem());
            iconId = key == null ? "" : key.toString();
        }
        QuestNetwork.CHANNEL.sendToServer(new CreateQuestPacket(
                title,
                this.descriptionBox.getValue().trim(),
                this.itemsBox.getValue().trim(),
                iconId,
                this.visibleBox.getValue().trim(),
                parseNumber(this.rewardBox.getValue()),
                this.main));
        this.minecraft.setScreen(this.parent);
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean pick = this.picking;
        this.titleBox.setVisible(!pick);
        this.descriptionBox.setVisible(!pick);
        this.itemsBox.setVisible(!pick);
        this.visibleBox.setVisible(!pick);
        this.rewardBox.setVisible(!pick);
        this.categoryButton.visible = !pick;
        this.categoryButton.setMessage(Component.literal(this.main ? "Основной" : "Побочный"));
        this.cancelButton.visible = !pick;
        this.createButton.visible = !pick;
        this.backButton.visible = pick;

        int center = this.dialogX + this.dialogW / 2;
        graphics.drawCenteredString(this.font, pick ? "Выберите иконку из инвентаря" : this.title.getString(),
                center, this.dialogY + 8, COLOR_TEXT);

        ItemStack hovered = ItemStack.EMPTY;
        if (pick) {
            hovered = ItemPicker.render(graphics, this.font, pickerX(), pickerY(), mouseX, mouseY);
        } else {
            int left = this.dialogX + 12;
            int top = this.dialogY + 22;
            graphics.drawString(this.font, "Название задания", left, top, COLOR_GRAY, true);
            graphics.drawString(this.font, "Описание задания", left, top + LABEL_STEP, COLOR_GRAY, true);
            graphics.drawString(this.font, "Предметы (id количество, через запятую)", left,
                    top + LABEL_STEP * 2, COLOR_GRAY, true);
            graphics.drawString(this.font, "Кому показать (пусто или @a — всем)", left,
                    top + LABEL_STEP * 3, COLOR_GRAY, true);
            graphics.drawString(this.font, "Награда", left, top + LABEL_STEP * 4, COLOR_GRAY, true);
            graphics.drawString(this.font, "Иконка", iconX() - this.font.width("Иконка") - 6,
                    top + LABEL_STEP * 4 + 13, COLOR_GRAY, true);

            ItemPicker.drawSlot(graphics, iconX(), iconY());
            if (!this.icon.isEmpty()) {
                graphics.renderItem(this.icon, iconX() + 1, iconY() + 1);
            }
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
        boolean onSlot = mouseX >= iconX() && mouseX < iconX() + ItemPicker.SLOT
                && mouseY >= iconY() && mouseY < iconY() + ItemPicker.SLOT;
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
