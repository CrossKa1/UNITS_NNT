package com.unitsnnt.client;

import com.unitsnnt.item.UnitsItems;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Вкладка «Улучшения»: модель игрока в центре, от неё отходит небольшое дерево улучшений, а рядом с
 * головой — веточки с ячейками. Ячейки оформлены как минималистичные чипы одной палитры.
 * Клик по пустой ячейке вставляет чип из инвентаря, клик по занятой — извлекает его.
 * Чип ночного зрения (units_nnt:nightvision_chip) даёт ночное зрение, пока лежит в ячейке.
 */
final class UpgradesTab {

    private static final int SLOT = 20;
    private static final int SLOT_COUNT = 4;
    private static final int MODEL_SCALE = 46;
    private static final long CLICK_COOLDOWN_MILLIS = 250L;

    private static final int COLOR_TREE = 0xFF2E8B4F;
    private static final int COLOR_TREE_LIGHT = 0xFF55C27D;
    private static final int COLOR_GRAY = 0xFFB5C4BA;

    private final MainMenuScreen screen;
    private int x;
    private int y;
    private int w;
    private int h;

    private int centerX;
    private int feetY;
    private int headY;
    private int torsoY;
    private final int[] slotCenterX = new int[SLOT_COUNT];
    private final int[] slotCenterY = new int[SLOT_COUNT];
    private long clickLockUntil;

    UpgradesTab(MainMenuScreen screen) {
        this.screen = screen;
    }

    void init(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;

        this.centerX = x + w / 2;
        this.feetY = y + h - 26;
        this.headY = this.feetY - 76;
        this.torsoY = this.feetY - 46;

        // 0 и 1 — веточки у головы, 2 и 3 — ветви дерева по бокам корпуса.
        this.slotCenterX[0] = this.centerX - 44;
        this.slotCenterY[0] = this.headY - 22;
        this.slotCenterX[1] = this.centerX + 44;
        this.slotCenterY[1] = this.headY - 22;
        this.slotCenterX[2] = this.centerX - 72;
        this.slotCenterY[2] = this.torsoY + 6;
        this.slotCenterX[3] = this.centerX + 72;
        this.slotCenterY[3] = this.torsoY + 6;
    }

    // ------------------------------------------------------------------ отрисовка

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        graphics.drawString(font, "Улучшения", this.x + 4, this.y + 2, 0xFFFFFFFF, true);

        drawTree(graphics);
        GuiUtil.drawPlayerModel(graphics, this.centerX, this.feetY, MODEL_SCALE, mouseX, mouseY);

        List<String> chips = ClientData.chips();
        for (int index = 0; index < SLOT_COUNT; index++) {
            int left = this.slotCenterX[index] - SLOT / 2;
            int top = this.slotCenterY[index] - SLOT / 2;
            if (!GuiAssets.draw(graphics, GuiAssets.Element.CHIP_SLOT, left, top, SLOT, SLOT)) {
                graphics.fill(left, top, left + SLOT, top + SLOT, COLOR_TREE_LIGHT);
                graphics.fill(left + 2, top + 2, left + SLOT - 2, top + SLOT - 2, 0xFF082E17);
            }

            String chip = index < chips.size() ? chips.get(index) : "";
            Item item = GuiUtil.resolveItem(chip);
            if (item != null) {
                graphics.renderItem(new ItemStack(item), left + 2, top + 2);
            }

            boolean hovered = mouseX >= left && mouseX < left + SLOT && mouseY >= top && mouseY < top + SLOT;
            if (hovered) {
                graphics.fill(left, top, left + SLOT, top + SLOT, 0x30FFFFFF);
                if (item == null) {
                    screen.setTooltip(List.of(Component.literal("Пустая ячейка"),
                            Component.literal("Нажмите, чтобы вставить чип из инвентаря")));
                } else {
                    screen.setTooltip(List.of(new ItemStack(item).getHoverName(),
                            Component.literal(item == UnitsItems.NIGHTVISION_CHIP.get()
                                    ? "Эффект: ночное зрение" : "Чип"),
                            Component.literal("Нажмите, чтобы извлечь")));
                }
            }
        }

        graphics.drawCenteredString(font, "Вставляйте чипы в ячейки — улучшения работают, пока чип внутри",
                this.centerX, this.y + this.h - 12, COLOR_GRAY);
    }

    /** Дерево: ствол от корпуса вниз, ветви к боковым ячейкам и тонкие веточки от головы. */
    private void drawTree(GuiGraphics graphics) {
        // ствол и «корни»
        graphics.fill(this.centerX - 1, this.torsoY, this.centerX + 1, this.feetY + 8, COLOR_TREE);
        graphics.fill(this.centerX - 12, this.feetY + 7, this.centerX + 12, this.feetY + 9, COLOR_TREE);

        // ветви к ячейкам 2 и 3 (толстые)
        for (int index = 2; index <= 3; index++) {
            int slotX = this.slotCenterX[index];
            int slotY = this.slotCenterY[index];
            int from = index == 2 ? slotX + SLOT / 2 : this.centerX + 10;
            int to = index == 2 ? this.centerX - 10 : slotX - SLOT / 2;
            graphics.fill(from, slotY - 1, to, slotY + 1, COLOR_TREE);
        }
        // веточки от головы к ячейкам 0 и 1 (тонкие)
        for (int index = 0; index <= 1; index++) {
            int slotX = this.slotCenterX[index];
            int slotY = this.slotCenterY[index];
            int from = index == 0 ? slotX : this.centerX + 10;
            int to = index == 0 ? this.centerX - 10 : slotX;
            graphics.fill(from, this.headY, to, this.headY + 1, COLOR_TREE_LIGHT);
            graphics.fill(slotX, slotY + SLOT / 2, slotX + 1, this.headY + 1, COLOR_TREE_LIGHT);
        }
        // узлы
        for (int index = 0; index < SLOT_COUNT; index++) {
            int nodeX = index < 2 ? this.slotCenterX[index] : (index == 2 ? this.centerX - 10 : this.centerX + 10);
            int nodeY = index < 2 ? this.headY : this.slotCenterY[index];
            graphics.fill(nodeX - 2, nodeY - 2, nodeX + 2, nodeY + 2, COLOR_TREE_LIGHT);
        }
    }

    // ------------------------------------------------------------------ ввод

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        for (int index = 0; index < SLOT_COUNT; index++) {
            int left = this.slotCenterX[index] - SLOT / 2;
            int top = this.slotCenterY[index] - SLOT / 2;
            if (mouseX >= left && mouseX < left + SLOT && mouseY >= top && mouseY < top + SLOT) {
                long now = System.currentTimeMillis();
                if (now >= this.clickLockUntil) {
                    this.clickLockUntil = now + CLICK_COOLDOWN_MILLIS;
                    List<String> chips = ClientData.chips();
                    boolean empty = index >= chips.size() || chips.get(index).isEmpty();
                    QuestNetwork.CHANNEL.sendToServer(new Packets.ChipPacket(index, empty));
                }
                return true;
            }
        }
        return false;
    }
}
