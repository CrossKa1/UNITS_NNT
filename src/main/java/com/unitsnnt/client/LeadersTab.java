package com.unitsnnt.client;

import com.unitsnnt.leaders.LeaderEntry;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Вкладка «Лидеры»: сетка игроков (топ-5 в рамках), профиль игрока, кнопки «Профиль» и «Настройки»
 * справа внизу, «Настроить лидеры» слева внизу (OP или креатив), «Перевод» в профиле справа сверху.
 */
final class LeadersTab {

    private record Hit(UUID id, int x1, int y1, int x2, int y2) {
    }

    private static final int COLUMNS = 5;
    private static final int ROW_HEIGHT = 46;
    private static final int FOOTER = 24;
    private static final int PROFILE_ROW = 15;
    private static final long REQUEST_INTERVAL_MILLIS = 1500L;

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_GRAY = 0xFFB5C4BA;
    private static final int COLOR_DIM = 0xFF8FA396;
    private static final int COLOR_GOLD = 0xFFFFD84A;
    private static final int COLOR_GREEN = 0xFF55FF55;
    private static final int COLOR_RED = 0xFFFF5555;
    private static final int COLOR_DEACTIVATED = 0xFF8A8A8A;

    private final MainMenuScreen screen;
    private int x;
    private int y;
    private int w;
    private int h;

    private UUID viewing;
    private double scroll;
    private int maxScroll;
    private long lastRequestMillis;
    private final List<Hit> hits = new ArrayList<>();

    private StyledButton adminButton;
    private StyledButton profileButton;
    private StyledButton settingsButton;
    private StyledButton backButton;
    private StyledButton transferButton;
    private StyledButton repButton;
    private StyledButton naivButton;
    private StyledButton jobButton;

    LeadersTab(MainMenuScreen screen) {
        this.screen = screen;
    }

    void init(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;

        this.adminButton = screen.register(new StyledButton(x, y + h - 18, 110, 18, Component.literal("Настроить лидеры"),
                button -> screen.showDialog(new LeaderAdminScreen(screen)),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.profileButton = screen.register(new StyledButton(x + w - 18 - 44, y + h - 18 - 4, 18, 18, Component.empty(),
                button -> openProfile(GuiUtil.selfId()), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED,
                GuiAssets.Element.PROFILE_ICON));
        this.settingsButton = screen.register(new StyledButton(x + w - 18 - 44, y + h - 18 - 4, 18, 18, Component.empty(),
                button -> screen.showDialog(new SettingsScreen(screen)), GuiAssets.Element.BUTTON,
                GuiAssets.Element.BUTTON_DISABLED, GuiAssets.Element.SETTINGS_ICON));

        this.backButton = screen.register(new StyledButton(x, y, 60, 16, Component.literal("Назад"),
                button -> this.viewing = null, GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.transferButton = screen.register(new StyledButton(x + w - 90, y, 90, 16, Component.literal("Перевод"),
                button -> openTransfer(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));

        this.repButton = screen.register(new StyledButton(x + w - 112, rowY(6) - 2, 112, 14, Component.literal("Изменить"),
                button -> editReputation(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.naivButton = screen.register(new StyledButton(x + w - 112, rowY(7) - 2, 112, 14, Component.literal("Изменить"),
                button -> editNaiv(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.jobButton = screen.register(new StyledButton(x + w - 112, rowY(8) - 2, 112, 14,
                Component.literal("Изменить должность"), button -> editJob(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private int rowY(int index) {
        return this.y + 24 + index * PROFILE_ROW;
    }

    /** Открывает профиль игрока (в том числе скрытого или отсутствующего в списке). */
    void openProfile(UUID id) {
        this.viewing = id;
        this.lastRequestMillis = System.currentTimeMillis();
        QuestNetwork.CHANNEL.sendToServer(new Packets.ProfileRequestPacket(id));
    }

    void reset() {
        this.viewing = null;
    }

    private LeaderEntry entry() {
        return this.viewing == null ? null : ClientData.profile(this.viewing);
    }

    // ------------------------------------------------------------------ действия

    private void openTransfer() {
        LeaderEntry entry = entry();
        if (entry != null && !entry.id().equals(GuiUtil.selfId())) {
            screen.showDialog(new TransferScreen(screen, entry.name()));
        }
    }

    private void editReputation() {
        LeaderEntry entry = entry();
        if (entry == null) {
            return;
        }
        final UUID id = entry.id();
        screen.showDialog(new InputDialogScreen(screen, "Репутация (0-1000)", String.valueOf(entry.reputation()), 4, true,
                text -> QuestNetwork.CHANNEL.sendToServer(new Packets.ProfileEditPacket(id, 0, text))));
    }

    private void editNaiv() {
        LeaderEntry entry = entry();
        if (entry == null) {
            return;
        }
        final UUID id = entry.id();
        screen.showDialog(new InputDialogScreen(screen, "НАИВ (до 50 символов)", entry.naiv(), LeaderEntry.MAX_NAIV, false,
                text -> QuestNetwork.CHANNEL.sendToServer(new Packets.ProfileEditPacket(id, 1, text))));
    }

    private void editJob() {
        LeaderEntry entry = entry();
        if (entry == null) {
            return;
        }
        final UUID id = entry.id();
        screen.showDialog(new ChoiceDialogScreen(screen, "Должность", LeaderEntry.JOB_NAMES, LeaderEntry.JOB_COLORS,
                job -> QuestNetwork.CHANNEL.sendToServer(new Packets.ProfileEditPacket(id, 2, String.valueOf(job)))));
    }

    // ------------------------------------------------------------------ состояние виджетов

    void updateWidgets(boolean shown) {
        boolean list = shown && this.viewing == null;
        boolean profile = shown && this.viewing != null;
        LeaderEntry entry = profile ? entry() : null;
        boolean self = entry != null && entry.id().equals(GuiUtil.selfId());
        boolean admin = profile && entry != null && GuiUtil.isAdmin();

        this.adminButton.visible = list && GuiUtil.isAdmin();
        this.profileButton.visible = list;
        this.settingsButton.visible = profile && self;
        this.backButton.visible = profile;
        this.transferButton.visible = profile && entry != null && !self;
        this.repButton.visible = admin;
        this.naivButton.visible = admin;
        this.jobButton.visible = admin;
    }

    // ------------------------------------------------------------------ отрисовка

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        if (this.viewing == null) {
            renderGrid(graphics, font, mouseX, mouseY);
            this.adminButton.render(graphics, mouseX, mouseY, partialTick);
            this.profileButton.render(graphics, mouseX, mouseY, partialTick);
        } else {
            renderProfile(graphics, font);
            this.backButton.render(graphics, mouseX, mouseY, partialTick);
            this.transferButton.render(graphics, mouseX, mouseY, partialTick);
            this.settingsButton.render(graphics, mouseX, mouseY, partialTick);
            this.repButton.render(graphics, mouseX, mouseY, partialTick);
            this.naivButton.render(graphics, mouseX, mouseY, partialTick);
            this.jobButton.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    private void renderGrid(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        this.hits.clear();
        List<LeaderEntry> entries = ClientData.leaders();
        int viewHeight = this.h - FOOTER;
        if (entries.isEmpty()) {
            graphics.drawCenteredString(font, "Лидеров пока нет", this.x + this.w / 2, this.y + viewHeight / 2 - 4, COLOR_DIM);
            return;
        }

        int cellW = this.w / COLUMNS;
        int rows = (entries.size() + COLUMNS - 1) / COLUMNS;
        int total = rows * ROW_HEIGHT;
        this.maxScroll = Math.max(0, total - viewHeight);
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll);

        graphics.enableScissor(this.x, this.y, this.x + this.w, this.y + viewHeight);
        for (int index = 0; index < entries.size(); index++) {
            LeaderEntry entry = entries.get(index);
            int cx = this.x + (index % COLUMNS) * cellW;
            int cy = this.y + (index / COLUMNS) * ROW_HEIGHT - (int) this.scroll;
            if (cy + ROW_HEIGHT <= this.y || cy >= this.y + viewHeight) {
                continue;
            }
            int top = Math.max(cy, this.y);
            int bottom = Math.min(cy + ROW_HEIGHT, this.y + viewHeight);
            boolean hovered = mouseX >= cx && mouseX < cx + cellW && mouseY >= top && mouseY < bottom;
            this.hits.add(new Hit(entry.id(), cx, top, cx + cellW, bottom));

            if (!GuiAssets.draw(graphics, GuiAssets.Element.LEADER_CELL, cx, cy, cellW, ROW_HEIGHT)) {
                graphics.fill(cx + 1, cy + 1, cx + cellW - 1, cy + ROW_HEIGHT - 1, 0x30FFFFFF);
            }
            drawFrame(graphics, entry, cx, cy, cellW);
            if (hovered) {
                graphics.fill(cx, cy, cx + cellW, cy + ROW_HEIGHT, 0x22FFFFFF);
            }

            GuiUtil.drawHead(graphics, entry.id(), cx + (cellW - 20) / 2, cy + 4, 20);
            if (entry.rank() > 0) {
                graphics.drawString(font, "#" + entry.rank(), cx + 4, cy + 4, COLOR_GOLD, true);
            }
            int nickColor = entry.deactivated() ? COLOR_DEACTIVATED : COLOR_TEXT;
            String nick = font.plainSubstrByWidth(entry.name(), cellW - 4);
            graphics.drawString(font, nick, cx + (cellW - font.width(nick)) / 2, cy + 26, nickColor, true);
            String balance = entry.balance() < 0 ? "-" : GuiUtil.compact(entry.balance());
            graphics.drawString(font, balance, cx + (cellW - font.width(balance)) / 2, cy + 36,
                    entry.deactivated() ? COLOR_DEACTIVATED : COLOR_GOLD, true);
        }
        graphics.disableScissor();

        if (this.maxScroll > 0) {
            int thumbHeight = Math.max(16, viewHeight * viewHeight / total);
            int thumbTop = this.y + (int) ((viewHeight - thumbHeight) * (this.scroll / this.maxScroll));
            graphics.fill(this.x + this.w - 3, this.y, this.x + this.w, this.y + viewHeight, 0x40FFFFFF);
            graphics.fill(this.x + this.w - 3, thumbTop, this.x + this.w, thumbTop + thumbHeight, 0xFFAAAAAA);
        }
    }

    /** Топ-5: золото, серебро, медь, серые рамки 4 и 5 места (деактивированные без рамки). */
    private void drawFrame(GuiGraphics graphics, LeaderEntry entry, int cx, int cy, int cellW) {
        if (entry.rank() < 1 || entry.rank() > 5 || entry.deactivated()) {
            return;
        }
        GuiAssets.Element element = switch (entry.rank()) {
            case 1 -> GuiAssets.Element.FRAME_GOLD;
            case 2 -> GuiAssets.Element.FRAME_SILVER;
            case 3 -> GuiAssets.Element.FRAME_COPPER;
            default -> GuiAssets.Element.FRAME_GRAY;
        };
        if (GuiAssets.draw(graphics, element, cx, cy, cellW, ROW_HEIGHT)) {
            return;
        }
        int color = switch (entry.rank()) {
            case 1 -> 0xFFFFCE28;
            case 2 -> 0xFFBEC4CE;
            case 3 -> 0xFFC87838;
            default -> 0xFF787878;
        };
        graphics.fill(cx, cy, cx + cellW, cy + 2, color);
        graphics.fill(cx, cy + ROW_HEIGHT - 2, cx + cellW, cy + ROW_HEIGHT, color);
        graphics.fill(cx, cy, cx + 2, cy + ROW_HEIGHT, color);
        graphics.fill(cx + cellW - 2, cy, cx + cellW, cy + ROW_HEIGHT, color);
    }

    private void renderProfile(GuiGraphics graphics, Font font) {
        LeaderEntry entry = entry();
        if (entry == null) {
            long now = System.currentTimeMillis();
            if (now - this.lastRequestMillis > REQUEST_INTERVAL_MILLIS) {
                this.lastRequestMillis = now;
                QuestNetwork.CHANNEL.sendToServer(new Packets.ProfileRequestPacket(this.viewing));
            }
            graphics.drawCenteredString(font, "Загрузка профиля...", this.x + this.w / 2, this.y + this.h / 2 - 4, COLOR_DIM);
            return;
        }

        GuiUtil.drawHead(graphics, entry.id(), this.x + 4, rowY(0), 32);
        int labelX = this.x + 44;
        boolean admin = GuiUtil.isAdmin();
        int free = this.x + this.w - 116 - labelX; // место до кнопок изменения

        line(graphics, font, labelX, 0, "#Место:", entry.rank() > 0 ? Integer.toString(entry.rank()) : "-", COLOR_GOLD);
        line(graphics, font, labelX, 1, "Ник:", entry.name(), COLOR_TEXT);

        String status;
        int statusColor;
        if (entry.deactivated()) {
            status = "Деактивирован";
            statusColor = COLOR_DEACTIVATED;
        } else if (entry.online()) {
            status = "Онлайн";
            statusColor = COLOR_GREEN;
        } else {
            status = "Офлайн";
            statusColor = COLOR_RED;
        }
        line(graphics, font, labelX, 2, "Статус:", status + (entry.hidden() ? " (скрытый)" : ""), statusColor);
        line(graphics, font, labelX, 3, "Смертей:", Integer.toString(entry.deaths()), COLOR_TEXT);

        // Валюта: жёлтым, рядом иконка валюты; скрытая у других показывается как «-».
        int currencyY = rowY(4);
        String label = "Валюты:";
        graphics.drawString(font, label, labelX, currencyY, COLOR_GRAY, true);
        int valueX = labelX + font.width(label) + 5;
        String balance = entry.balance() < 0 ? "-" : Long.toString(entry.balance());
        graphics.drawString(font, balance, valueX, currencyY, COLOR_GOLD, true);
        GuiUtil.drawCurrencyIcon(graphics, valueX + font.width(balance) + 4, currencyY, 8);

        line(graphics, font, labelX, 5, "Выполненных квестов:", Integer.toString(entry.quests()), COLOR_TEXT);
        line(graphics, font, labelX, 6, "Репутация:", Integer.toString(entry.reputation()),
                LeaderEntry.reputationColor(entry.reputation()));

        String naiv = entry.naiv().isEmpty() ? "-" : entry.naiv();
        int naivWidth = admin ? free - font.width("НАИВ:") - 5 : this.w;
        line(graphics, font, labelX, 7, "НАИВ:", font.plainSubstrByWidth(naiv, Math.max(20, naivWidth)),
                entry.naiv().isEmpty() ? COLOR_DIM : COLOR_TEXT);
        line(graphics, font, labelX, 8, "Должность:", LeaderEntry.jobName(entry.job()), LeaderEntry.jobColor(entry.job()));
    }

    private void line(GuiGraphics graphics, Font font, int labelX, int row, String label, String value, int color) {
        int rowY = rowY(row);
        graphics.drawString(font, label, labelX, rowY, COLOR_GRAY, true);
        graphics.drawString(font, value, labelX + font.width(label) + 5, rowY, color, true);
    }

    // ------------------------------------------------------------------ ввод

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || this.viewing != null) {
            return false;
        }
        for (Hit hit : this.hits) {
            if (mouseX >= hit.x1() && mouseX < hit.x2() && mouseY >= hit.y1() && mouseY < hit.y2()) {
                openProfile(hit.id());
                return true;
            }
        }
        return false;
    }

    boolean mouseScrolled(double delta) {
        if (this.viewing == null) {
            this.scroll = Mth.clamp(this.scroll - delta * 12, 0.0, this.maxScroll);
        }
        return true;
    }
}
