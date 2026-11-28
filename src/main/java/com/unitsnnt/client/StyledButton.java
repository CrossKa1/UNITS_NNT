package com.unitsnnt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Кнопка меню: рисуется картинкой из папки интерфейса, ресурс-пака или встроенной зелёной текстурой.
 * Ванильный вид кнопки Minecraft не используется. Поверх можно положить иконку (профиль, настройки).
 */
public final class StyledButton extends Button {

    private final GuiAssets.Element normal;
    private final GuiAssets.Element disabled;
    private final GuiAssets.Element icon;

    public StyledButton(int x, int y, int width, int height, Component message, OnPress onPress,
                        GuiAssets.Element normal, GuiAssets.Element disabled) {
        this(x, y, width, height, message, onPress, normal, disabled, null);
    }

    public StyledButton(int x, int y, int width, int height, Component message, OnPress onPress,
                        GuiAssets.Element normal, GuiAssets.Element disabled, GuiAssets.Element icon) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
        this.normal = normal;
        this.disabled = disabled;
        this.icon = icon;
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        int w = this.getWidth();
        int h = this.getHeight();

        GuiAssets.Element element = this.active ? this.normal : this.disabled;
        if (!GuiAssets.draw(graphics, element, x, y, w, h)) {
            // Запасной вид, если картинок нет совсем: тоже зелёный, а не ванильный.
            int border = this.active ? 0xFF55C27D : 0xFF4A5A50;
            int fill = this.active ? 0xFF2A7A44 : 0xFF26332B;
            graphics.fill(x, y, x + w, y + h, border);
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        }
        if (this.active && this.isHoveredOrFocused()) {
            graphics.fill(x, y, x + w, y + h, 0x22FFFFFF);
        }

        if (this.icon != null) {
            int size = Math.min(w, h) - 4;
            GuiAssets.draw(graphics, this.icon, x + (w - size) / 2, y + (h - size) / 2, size, size);
        }
        if (!this.getMessage().getString().isEmpty()) {
            graphics.drawCenteredString(Minecraft.getInstance().font, this.getMessage(),
                    x + w / 2, y + (h - 8) / 2, this.active ? 0xFFFFFFFF : 0xFFA0A0A0);
        }
    }
}
