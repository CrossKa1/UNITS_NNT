package com.unitsnnt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Сетка инвентаря игрока для выбора предмета в диалогах креатива
 * (3 ряда основного инвентаря и хотбар под ними). Предмет выбирается кликом.
 */
public final class ItemPicker {

    public static final int SLOT = 18;
    public static final int COLUMNS = 9;
    public static final int WIDTH = COLUMNS * SLOT;
    public static final int HEIGHT = 4 * SLOT + 4;

    private ItemPicker() {
    }

    /**
     * Рисует сетку.
     *
     * @return предмет под курсором (или {@link ItemStack#EMPTY}) — подсказку рисует вызывающий код
     */
    public static ItemStack render(GuiGraphics graphics, Font font, int x, int y, int mouseX, int mouseY) {
        Inventory inventory = inventory();
        ItemStack hovered = ItemStack.EMPTY;
        if (inventory == null) {
            return hovered;
        }
        for (int index = 0; index < 36; index++) {
            int slotX = slotX(x, index);
            int slotY = slotY(y, index);
            drawSlot(graphics, slotX, slotY);

            ItemStack stack = inventory.items.get(index);
            if (!stack.isEmpty()) {
                graphics.renderItem(stack, slotX + 1, slotY + 1);
                graphics.renderItemDecorations(font, stack, slotX + 1, slotY + 1);
            }
            if (mouseX >= slotX && mouseX < slotX + SLOT && mouseY >= slotY && mouseY < slotY + SLOT) {
                graphics.fill(slotX + 1, slotY + 1, slotX + SLOT - 1, slotY + SLOT - 1, 0x55FFFFFF);
                hovered = stack;
            }
        }
        return hovered;
    }

    /** @return копия предмета (количество 1) под курсором или {@link ItemStack#EMPTY} */
    public static ItemStack pick(int x, int y, double mouseX, double mouseY) {
        Inventory inventory = inventory();
        if (inventory == null) {
            return ItemStack.EMPTY;
        }
        for (int index = 0; index < 36; index++) {
            int slotX = slotX(x, index);
            int slotY = slotY(y, index);
            if (mouseX >= slotX && mouseX < slotX + SLOT && mouseY >= slotY && mouseY < slotY + SLOT) {
                ItemStack stack = inventory.items.get(index);
                if (stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                ItemStack copy = stack.copy();
                copy.setCount(1);
                return copy;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Рисует один слот (PNG slot.png или стандартный вид). */
    public static void drawSlot(GuiGraphics graphics, int x, int y) {
        if (GuiAssets.draw(graphics, GuiAssets.Element.SLOT, x, y, SLOT, SLOT)) {
            return;
        }
        graphics.fill(x, y, x + SLOT, y + SLOT, 0xFF2E8B4F);
        graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xFF0A2E17);
    }

    private static Inventory inventory() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? null : minecraft.player.getInventory();
    }

    // Номера слотов: 0-8 — хотбар, 9-35 — основной инвентарь.
    private static int slotX(int x, int index) {
        int column = index >= 9 ? (index - 9) % 9 : index;
        return x + column * SLOT;
    }

    private static int slotY(int y, int index) {
        if (index >= 9) {
            return y + ((index - 9) / 9) * SLOT;
        }
        return y + 3 * SLOT + 4;
    }
}
