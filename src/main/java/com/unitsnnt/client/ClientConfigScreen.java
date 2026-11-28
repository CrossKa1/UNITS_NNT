package com.unitsnnt.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Экран настроек клиента (кнопка Config в списке модов). Редактирует те же значения,
 * что лежат в {@code config/units_nnt-client.toml}, и сразу сохраняет их в файл.
 *
 * <p>Неверные значения подсвечиваются красным и не сохраняются, пока не исправлены.
 * Escape или «Отмена» закрывают экран без изменений.</p>
 */
public final class ClientConfigScreen extends Screen {

    /** Строка списка: либо заголовок раздела, либо настройка с полем ввода. */
    private record Line(String header, QuestHudConfig.Option option, EditBox box) {
    }

    private static final int MAX_PANEL_WIDTH = 380;
    private static final int ROW_HEIGHT = 28;
    private static final int HEADER_HEIGHT = 18;
    private static final int SWATCH = 14;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLL_STEP = 14;
    private static final long STATUS_LIFETIME_MILLIS = 5000L;

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_HINT = 0xFF8FA396;
    private static final int COLOR_HEADER = 0xFF55FF55;
    private static final int COLOR_INPUT_OK = 0xFFE0E0E0;
    private static final int COLOR_INPUT_BAD = 0xFFFF5555;

    private final Screen parent;
    private final Map<QuestHudConfig.Option, String> savedText = new HashMap<>();
    private final List<Line> lines = new ArrayList<>();

    private int listLeft;
    private int listRight;
    private int labelWidth;
    private int viewTop;
    private int viewBottom;
    private double scroll;
    private int maxScroll;

    private String status = "";
    private boolean statusOk;
    private long statusTime;

    public ClientConfigScreen(Screen parent) {
        super(Component.literal("Quest HUD — настройки клиента"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        // При изменении размера окна init вызывается заново: запоминаем набранный текст.
        for (Line line : this.lines) {
            if (line.box() != null) {
                this.savedText.put(line.option(), line.box().getValue());
            }
        }
        this.lines.clear();

        int panelW = Math.min(MAX_PANEL_WIDTH, this.width - 20);
        this.listLeft = (this.width - panelW) / 2;
        this.listRight = this.listLeft + panelW;
        this.labelWidth = (int) (panelW * 0.42);
        this.viewTop = 34;
        this.viewBottom = this.height - 46;

        String lastSection = null;
        for (QuestHudConfig.Option option : QuestHudConfig.options()) {
            if (!option.section().equals(lastSection)) {
                this.lines.add(new Line(option.section(), null, null));
                lastSection = option.section();
            }
            int boxX = this.listLeft + this.labelWidth + 4;
            int swatch = option.type() == QuestHudConfig.OptionType.COLOR ? SWATCH + 4 : 0;
            int boxW = this.listRight - boxX - swatch - SCROLLBAR_WIDTH - 4;

            EditBox box = this.addWidget(new EditBox(this.font, boxX, 0, boxW, 18, Component.literal(option.label())));
            box.setMaxLength(260);
            box.setValue(this.savedText.getOrDefault(option, option.getter().get()));
            this.lines.add(new Line(null, option, box));
        }

        int buttonW = 110;
        int total = buttonW * 3 + 8;
        int x = this.width / 2 - total / 2;
        int y = this.height - 28;
        this.addRenderableWidget(Button.builder(Component.literal("Сохранить"), button -> saveAndClose())
                .bounds(x, y, buttonW, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Сбросить"), button -> resetToDefaults())
                .bounds(x + buttonW + 4, y, buttonW, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Отмена"), button -> this.onClose())
                .bounds(x + (buttonW + 4) * 2, y, buttonW, 20).build());
    }

    // =====================================================================================
    // Действия
    // =====================================================================================

    private void saveAndClose() {
        for (Line line : this.lines) {
            if (line.box() != null && !line.option().isValid(line.box().getValue())) {
                setStatus("Исправьте значения, подсвеченные красным.", false);
                return;
            }
        }
        for (Line line : this.lines) {
            if (line.box() == null) {
                continue;
            }
            String text = line.box().getValue();
            if (!text.trim().equals(line.option().getter().get())) {
                line.option().setter().accept(text);
            }
        }
        QuestHudConfig.save();
        this.minecraft.setScreen(this.parent);
    }

    private void resetToDefaults() {
        for (Line line : this.lines) {
            if (line.box() != null) {
                line.box().setValue(line.option().defaultValue().get());
            }
        }
        setStatus("Значения по умолчанию подставлены. Нажмите «Сохранить».", true);
    }

    private void setStatus(String text, boolean ok) {
        this.status = text;
        this.statusOk = ok;
        this.statusTime = System.currentTimeMillis();
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.parent);
    }

    // =====================================================================================
    // Отрисовка
    // =====================================================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 12, COLOR_TEXT);
        graphics.fill(this.listLeft - 4, this.viewTop - 2, this.listRight + 4, this.viewBottom + 2, 0xA00B3D1E);

        int contentHeight = 0;
        for (Line line : this.lines) {
            contentHeight += line.header() != null ? HEADER_HEIGHT : ROW_HEIGHT;
        }
        int viewHeight = this.viewBottom - this.viewTop;
        this.maxScroll = Math.max(0, contentHeight - viewHeight);
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll);

        graphics.enableScissor(this.listLeft - 4, this.viewTop, this.listRight + 4, this.viewBottom);
        int y = this.viewTop - (int) this.scroll;
        for (Line line : this.lines) {
            if (line.header() != null) {
                graphics.drawString(this.font, line.header(), this.listLeft, y + 5, COLOR_HEADER, true);
                graphics.fill(this.listLeft, y + 16, this.listRight - SCROLLBAR_WIDTH - 4, y + 17, 0x6055FF55);
                y += HEADER_HEIGHT;
                continue;
            }
            drawRow(graphics, line, y, mouseX, mouseY, partialTick);
            y += ROW_HEIGHT;
        }
        graphics.disableScissor();

        if (this.maxScroll > 0) {
            int barLeft = this.listRight - SCROLLBAR_WIDTH;
            int thumbHeight = Math.max(16, viewHeight * viewHeight / contentHeight);
            int thumbTop = this.viewTop + (int) ((viewHeight - thumbHeight) * (this.scroll / this.maxScroll));
            graphics.fill(barLeft, this.viewTop, this.listRight, this.viewBottom, 0x40FFFFFF);
            graphics.fill(barLeft, thumbTop, this.listRight, thumbTop + thumbHeight, 0xFFAAAAAA);
        }

        if (!this.status.isEmpty() && System.currentTimeMillis() - this.statusTime < STATUS_LIFETIME_MILLIS) {
            graphics.drawCenteredString(this.font, this.status, this.width / 2, this.height - 40,
                    this.statusOk ? 0xFF55FF55 : 0xFFFF5555);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawRow(GuiGraphics graphics, Line line, int y, int mouseX, int mouseY, float partialTick) {
        QuestHudConfig.Option option = line.option();
        EditBox box = line.box();

        graphics.drawString(this.font, this.font.plainSubstrByWidth(option.label(), this.labelWidth),
                this.listLeft, y + 3, COLOR_TEXT, true);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(option.hint(), this.labelWidth),
                this.listLeft, y + 14, COLOR_HINT, false);

        // Поле показываем только если оно целиком в области списка, иначе оно ловило бы клики вне неё.
        boolean inside = y >= this.viewTop && y + ROW_HEIGHT <= this.viewBottom;
        box.setY(y + 5);
        box.setVisible(inside);
        box.setTextColor(option.isValid(box.getValue()) ? COLOR_INPUT_OK : COLOR_INPUT_BAD);
        if (inside) {
            box.render(graphics, mouseX, mouseY, partialTick);
        }

        if (option.type() == QuestHudConfig.OptionType.COLOR) {
            int swatchX = box.getX() + box.getWidth() + 4;
            Integer color = QuestHudConfig.parseColor(box.getValue());
            graphics.fill(swatchX - 1, y + 4, swatchX + SWATCH + 1, y + 5 + 18 - 3, 0xFF000000);
            graphics.fill(swatchX, y + 5, swatchX + SWATCH, y + 5 + 18 - 4, color != null ? (0xFF000000 | color) : 0xFF550000);
        }
    }

    // =====================================================================================
    // Ввод
    // =====================================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        // Клик мимо полей снимает фокус с активного поля.
        this.setFocused(null);
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.scroll = Mth.clamp(this.scroll - delta * SCROLL_STEP, 0.0, this.maxScroll);
        return true;
    }
}
