package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Редактор расположения уведомлений: затемнённый экран с примером уведомления, который можно зажать
 * и перетащить. «Сохранить» запоминает позицию, «Выйти» закрывает редактор без сохранения.
 */
public final class ToastPositionScreen extends Screen {

    private static final String SAMPLE_ICON = "minecraft:bell";
    private static final String SAMPLE_TITLE = "Пример уведомления";
    private static final String SAMPLE_TEXT = "Зажмите и перетащите меня в удобное место";

    private final Screen parent;
    private int left;
    private int top;
    private int toastHeight;
    private boolean dragging;
    private int grabX;
    private int grabY;

    public ToastPositionScreen(Screen parent) {
        super(Component.literal("Расположение уведомлений"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.toastHeight = ToastOverlay.height(this.font, SAMPLE_TEXT);
        // Начальное положение берём из сохранённых долей экрана.
        this.left = (int) Math.round(QuestHudConfig.toastX() * Math.max(0, this.width - ToastOverlay.WIDTH));
        this.top = (int) Math.round(QuestHudConfig.toastY() * Math.max(0, this.height - this.toastHeight));

        int buttonW = 110;
        int buttonY = this.height - 30;
        this.addRenderableWidget(new StyledButton(this.width / 2 - buttonW - 4, buttonY, buttonW, 20,
                Component.literal("Сохранить"), button -> save(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.addRenderableWidget(new StyledButton(this.width / 2 + 4, buttonY, buttonW, 20,
                Component.literal("Выйти"), button -> this.onClose(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private void save() {
        double fractionX = this.width - ToastOverlay.WIDTH > 0 ? this.left / (double) (this.width - ToastOverlay.WIDTH) : 1.0;
        double fractionY = this.height - this.toastHeight > 0 ? this.top / (double) (this.height - this.toastHeight) : 1.0;
        QuestHudConfig.setToastPosition(fractionX, fractionY);
        this.minecraft.setScreen(this.parent);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    private boolean overToast(double mouseX, double mouseY) {
        return mouseX >= this.left && mouseX < this.left + ToastOverlay.WIDTH
                && mouseY >= this.top && mouseY < this.top + this.toastHeight;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Экран затемнён: виден только пример уведомления.
        graphics.fill(0, 0, this.width, this.height, 0xE0000000);
        graphics.drawCenteredString(this.font, "Перетащите уведомление мышью", this.width / 2, 12, 0xFFB5C4BA);

        ToastOverlay.drawPanel(graphics, this.font, SAMPLE_ICON, SAMPLE_TITLE, SAMPLE_TEXT, this.left, this.top);
        int outline = this.dragging || overToast(mouseX, mouseY) ? 0xFFFFD84A : 0x6055C27D;
        graphics.fill(this.left - 2, this.top - 2, this.left + ToastOverlay.WIDTH + 2, this.top - 1, outline);
        graphics.fill(this.left - 2, this.top + this.toastHeight + 1, this.left + ToastOverlay.WIDTH + 2,
                this.top + this.toastHeight + 2, outline);
        graphics.fill(this.left - 2, this.top - 2, this.left - 1, this.top + this.toastHeight + 2, outline);
        graphics.fill(this.left + ToastOverlay.WIDTH + 1, this.top - 2, this.left + ToastOverlay.WIDTH + 2,
                this.top + this.toastHeight + 2, outline);

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && overToast(mouseX, mouseY)) {
            this.dragging = true;
            this.grabX = (int) mouseX - this.left;
            this.grabY = (int) mouseY - this.top;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.dragging) {
            this.left = Math.max(0, Math.min(this.width - ToastOverlay.WIDTH, (int) mouseX - this.grabX));
            this.top = Math.max(0, Math.min(this.height - this.toastHeight, (int) mouseY - this.grabY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
