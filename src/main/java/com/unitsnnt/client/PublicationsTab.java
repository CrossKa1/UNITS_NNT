package com.unitsnnt.client;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.social.Publication;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * Вкладка «Публикации»: подразделы «Газета» и «Уведомления». Список, чтение с лайками, дизлайками,
 * комментариями и удалением, создание. Права проверяет сервер, клиент лишь прячет лишние кнопки.
 */
final class PublicationsTab {

    private record Hit(long id, int x1, int y1, int x2, int y2) {
    }

    private static final int CARD_HEIGHT = 30;
    private static final int CARD_GAP = 4;
    private static final int SCROLLBAR = 4;
    private static final long REQUEST_INTERVAL_MILLIS = 1500L;
    private static final long CLICK_COOLDOWN_MILLIS = 250L;

    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_GRAY = 0xFFB5C4BA;
    private static final int COLOR_DIM = 0xFF8FA396;
    private static final int COLOR_GOLD = 0xFFFFD84A;
    private static final int COLOR_GREEN = 0xFF55FF55;
    private static final int COLOR_RED = 0xFFFF5555;
    private static final int COLOR_AQUA = 0xFF7FE8FF;

    private final MainMenuScreen screen;
    private int x;
    private int y;
    private int w;
    private int h;

    private int subTab = Publication.TYPE_NEWS;
    private long openedId = -1L;

    private StyledButton newsButton;
    private StyledButton noticeButton;
    private StyledButton createButton;
    private StyledButton backButton;
    private StyledButton likeButton;
    private StyledButton dislikeButton;
    private StyledButton commentsButton;
    private StyledButton deleteButton;

    private double listScroll;
    private int listMax;
    private double textScroll;
    private int textMax;
    private long lastRequestMillis;
    private long clickLockUntil;
    private final List<Hit> hits = new ArrayList<>();

    PublicationsTab(MainMenuScreen screen) {
        this.screen = screen;
    }

    void init(int x, int y, int w, int h) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;

        this.newsButton = screen.register(new StyledButton(x, y, 84, 18, Component.literal("Газета"),
                button -> selectSubTab(Publication.TYPE_NEWS), GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.noticeButton = screen.register(new StyledButton(x + 88, y, 96, 18, Component.literal("Уведомления"),
                button -> selectSubTab(Publication.TYPE_NOTICE), GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.createButton = screen.register(new StyledButton(x + w - 118, y, 118, 18, Component.empty(),
                button -> screen.showDialog(new CreatePublicationScreen(screen, this.subTab)),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));

        this.backButton = screen.register(new StyledButton(x, y, 70, 16, Component.literal("Назад"),
                button -> this.openedId = -1L, GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        int buttonW = (w - 12) / 4;
        int rowY = y + h - 18;
        this.likeButton = screen.register(new StyledButton(x, rowY, buttonW, 18, Component.empty(),
                button -> vote(true), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.dislikeButton = screen.register(new StyledButton(x + buttonW + 4, rowY, buttonW, 18, Component.empty(),
                button -> vote(false), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.commentsButton = screen.register(new StyledButton(x + (buttonW + 4) * 2, rowY, buttonW, 18, Component.empty(),
                button -> openComments(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.deleteButton = screen.register(new StyledButton(x + (buttonW + 4) * 3, rowY, buttonW, 18,
                Component.literal("Удалить"), button -> delete(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    // ------------------------------------------------------------------ состояние

    private void selectSubTab(int type) {
        this.subTab = type;
        this.listScroll = 0;
    }

    private Packets.Summary opened() {
        return this.openedId < 0 ? null : ClientData.publication(this.openedId);
    }

    private boolean canDelete(Packets.Summary item) {
        if (item.type() == Publication.TYPE_NOTICE) {
            return GuiUtil.isAdmin();
        }
        return GuiUtil.isAdmin() || item.authorId().equals(GuiUtil.selfId());
    }

    void updateWidgets(boolean shown) {
        Packets.Summary item = shown ? opened() : null;
        if (shown && this.openedId >= 0 && item == null) {
            this.openedId = -1L; // публикацию удалили
        }
        boolean inList = shown && this.openedId < 0;
        boolean inDetail = shown && item != null;

        this.newsButton.visible = inList;
        this.noticeButton.visible = inList;
        this.newsButton.active = this.subTab != Publication.TYPE_NEWS;
        this.noticeButton.active = this.subTab != Publication.TYPE_NOTICE;

        this.createButton.visible = inList && (this.subTab == Publication.TYPE_NEWS || GuiUtil.isCreative());
        this.createButton.setMessage(Component.literal(
                this.subTab == Publication.TYPE_NOTICE ? "Создать уведомление" : "Создать публикацию"));

        this.backButton.visible = inDetail;
        this.likeButton.visible = inDetail;
        this.commentsButton.visible = inDetail;
        this.dislikeButton.visible = inDetail && item.type() == Publication.TYPE_NEWS;
        this.deleteButton.visible = inDetail && canDelete(item);

        if (inDetail) {
            this.likeButton.setMessage(vote("Нравится: " + item.likes(), item.myVote() == 1));
            this.dislikeButton.setMessage(vote("Не нравится: " + item.dislikes(), item.myVote() == -1));
            this.commentsButton.setMessage(Component.literal("Комментарии: " + item.comments()));
        }
    }

    private static Component vote(String text, boolean mine) {
        Component base = Component.literal(text);
        return mine ? ((net.minecraft.network.chat.MutableComponent) base).withStyle(ChatFormatting.GOLD) : base;
    }

    private boolean lockClicks() {
        long now = System.currentTimeMillis();
        if (now < this.clickLockUntil) {
            return false;
        }
        this.clickLockUntil = now + CLICK_COOLDOWN_MILLIS;
        return true;
    }

    private void vote(boolean like) {
        if (this.openedId >= 0 && lockClicks()) {
            QuestNetwork.CHANNEL.sendToServer(new Packets.VotePacket(this.openedId, like));
        }
    }

    private void openComments() {
        if (this.openedId >= 0) {
            screen.showDialog(new CommentsScreen(screen, this.openedId));
        }
    }

    private void delete() {
        Packets.Summary item = opened();
        if (item == null || !canDelete(item)) {
            return;
        }
        final long id = item.id();
        Runnable action = () -> {
            QuestNetwork.CHANNEL.sendToServer(new Packets.DeletePublicationPacket(id));
            this.openedId = -1L;
        };
        if (item.type() == Publication.TYPE_NOTICE) {
            screen.showDialog(new ConfirmScreen(screen, "Точно удалить уведомление?", action));
        } else if (lockClicks()) {
            action.run();
        }
    }

    private void requestDetailIfNeeded(Packets.Summary item) {
        Packets.PublicationDetailPacket detail = ClientData.detail(item.id());
        boolean stale = detail == null || detail.comments().size() != item.comments();
        long now = System.currentTimeMillis();
        if (stale && now - this.lastRequestMillis > REQUEST_INTERVAL_MILLIS) {
            this.lastRequestMillis = now;
            QuestNetwork.CHANNEL.sendToServer(new Packets.DetailRequestPacket(item.id()));
        }
    }

    // ------------------------------------------------------------------ отрисовка

    void render(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        Packets.Summary item = opened();
        if (item != null) {
            renderDetail(graphics, font, item, mouseX, mouseY, partialTick);
        } else {
            renderList(graphics, font, mouseX, mouseY, partialTick);
        }
    }

    private static ItemStack iconOf(String id, int type) {
        Item item = GuiUtil.resolveItem(id);
        return new ItemStack(item != null ? item : (type == Publication.TYPE_NOTICE ? Items.BELL : Items.PAPER));
    }

    private void renderList(GuiGraphics graphics, Font font, int mouseX, int mouseY, float partialTick) {
        this.hits.clear();
        this.newsButton.render(graphics, mouseX, mouseY, partialTick);
        this.noticeButton.render(graphics, mouseX, mouseY, partialTick);
        this.createButton.render(graphics, mouseX, mouseY, partialTick);

        int top = this.y + 24;
        int viewHeight = this.h - 24;

        if (this.subTab == Publication.TYPE_NOTICE && ClientData.notificationsHidden()) {
            graphics.drawCenteredString(font, "Уведомления скрыты в настройках профиля",
                    this.x + this.w / 2, top + viewHeight / 2 - 4, COLOR_DIM);
            return;
        }

        List<Packets.Summary> items = new ArrayList<>();
        for (Packets.Summary summary : ClientData.publications()) {
            if (summary.type() == this.subTab) {
                items.add(summary);
            }
        }
        if (items.isEmpty()) {
            graphics.drawCenteredString(font, this.subTab == Publication.TYPE_NOTICE
                            ? "Уведомлений пока нет" : "Публикаций пока нет",
                    this.x + this.w / 2, top + viewHeight / 2 - 4, COLOR_DIM);
            return;
        }

        int total = items.size() * (CARD_HEIGHT + CARD_GAP) - CARD_GAP;
        this.listMax = Math.max(0, total - viewHeight);
        this.listScroll = Mth.clamp(this.listScroll, 0.0, this.listMax);
        int cardW = this.w - SCROLLBAR - 2;

        graphics.enableScissor(this.x, top, this.x + this.w, top + viewHeight);
        int cardY = top - (int) this.listScroll;
        for (Packets.Summary item : items) {
            int visTop = Math.max(cardY, top);
            int visBottom = Math.min(cardY + CARD_HEIGHT, top + viewHeight);
            boolean visible = visBottom > visTop;
            boolean hovered = visible && mouseX >= this.x && mouseX < this.x + cardW
                    && mouseY >= visTop && mouseY < visBottom;
            if (visible) {
                this.hits.add(new Hit(item.id(), this.x, visTop, this.x + cardW, visBottom));
            }

            if (!GuiAssets.draw(graphics, GuiAssets.Element.POST_CARD, this.x, cardY, cardW, CARD_HEIGHT)) {
                graphics.fill(this.x, cardY, this.x + cardW, cardY + CARD_HEIGHT, 0x30FFFFFF);
            }
            if (hovered) {
                graphics.fill(this.x, cardY, this.x + cardW, cardY + CARD_HEIGHT, 0x22FFFFFF);
            }

            graphics.renderItem(iconOf(item.icon(), item.type()), this.x + 6, cardY + (CARD_HEIGHT - 16) / 2);
            int textX = this.x + 28;
            graphics.drawString(font, font.plainSubstrByWidth(item.title(), cardW - 36), textX, cardY + 5, COLOR_TEXT, true);

            // Нижняя строка: автор слева, счётчики справа.
            graphics.drawString(font, font.plainSubstrByWidth(item.authorName(), 80), textX, cardY + 17, COLOR_DIM, true);
            int right = this.x + cardW - 6;
            String comments = "Комм.: " + item.comments();
            right -= font.width(comments);
            graphics.drawString(font, comments, right, cardY + 17, COLOR_AQUA, true);
            if (item.type() == Publication.TYPE_NEWS) {
                String dislikes = "-" + item.dislikes();
                right -= font.width(dislikes) + 8;
                graphics.drawString(font, dislikes, right, cardY + 17, COLOR_RED, true);
            }
            String likes = "+" + item.likes();
            right -= font.width(likes) + 8;
            graphics.drawString(font, likes, right, cardY + 17, COLOR_GREEN, true);

            cardY += CARD_HEIGHT + CARD_GAP;
        }
        graphics.disableScissor();

        if (this.listMax > 0) {
            int barLeft = this.x + this.w - SCROLLBAR;
            int thumbHeight = Math.max(16, viewHeight * viewHeight / total);
            int thumbTop = top + (int) ((viewHeight - thumbHeight) * (this.listScroll / this.listMax));
            graphics.fill(barLeft, top, barLeft + SCROLLBAR, top + viewHeight, 0x40FFFFFF);
            graphics.fill(barLeft, thumbTop, barLeft + SCROLLBAR, thumbTop + thumbHeight, 0xFFAAAAAA);
        }
    }

    private void renderDetail(GuiGraphics graphics, Font font, Packets.Summary item, int mouseX, int mouseY,
                              float partialTick) {
        requestDetailIfNeeded(item);
        this.backButton.render(graphics, mouseX, mouseY, partialTick);

        // Иконка и название.
        graphics.renderItem(iconOf(item.icon(), item.type()), this.x + 76, this.y);
        List<FormattedCharSequence> title = font.split(Component.literal(item.title()), this.w - 100);
        int titleY = this.y + Math.max(0, (16 - Math.min(2, title.size()) * font.lineHeight) / 2);
        for (int index = 0; index < Math.min(2, title.size()); index++) {
            graphics.drawString(font, title.get(index), this.x + 98, titleY + index * font.lineHeight, COLOR_TEXT, true);
        }
        graphics.drawString(font, "Автор: " + item.authorName(), this.x + 2, this.y + 22, COLOR_GOLD, true);

        int top = this.y + 36;
        int bottom = this.y + this.h - 24;
        int viewHeight = bottom - top;
        graphics.fill(this.x, top - 2, this.x + this.w, bottom + 2, 0x30000000);

        Packets.PublicationDetailPacket detail = ClientData.detail(item.id());
        if (detail == null) {
            graphics.drawCenteredString(font, "Загрузка...", this.x + this.w / 2, top + viewHeight / 2 - 4, COLOR_DIM);
        } else {
            List<FormattedCharSequence> lines = font.split(Component.literal(detail.text()), this.w - 14);
            int total = lines.size() * font.lineHeight;
            this.textMax = Math.max(0, total - viewHeight);
            this.textScroll = Mth.clamp(this.textScroll, 0.0, this.textMax);

            graphics.enableScissor(this.x, top, this.x + this.w, bottom);
            int lineY = top - (int) this.textScroll;
            for (FormattedCharSequence line : lines) {
                graphics.drawString(font, line, this.x + 4, lineY, COLOR_TEXT, true);
                lineY += font.lineHeight;
            }
            graphics.disableScissor();

            if (this.textMax > 0) {
                int thumbHeight = Math.max(16, viewHeight * viewHeight / total);
                int thumbTop = top + (int) ((viewHeight - thumbHeight) * (this.textScroll / this.textMax));
                graphics.fill(this.x + this.w - SCROLLBAR, top, this.x + this.w, bottom, 0x40FFFFFF);
                graphics.fill(this.x + this.w - SCROLLBAR, thumbTop, this.x + this.w, thumbTop + thumbHeight, 0xFFAAAAAA);
            }
        }

        this.likeButton.render(graphics, mouseX, mouseY, partialTick);
        this.dislikeButton.render(graphics, mouseX, mouseY, partialTick);
        this.commentsButton.render(graphics, mouseX, mouseY, partialTick);
        this.deleteButton.render(graphics, mouseX, mouseY, partialTick);
    }

    // ------------------------------------------------------------------ ввод

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || this.openedId >= 0) {
            return false;
        }
        for (Hit hit : this.hits) {
            if (mouseX >= hit.x1() && mouseX < hit.x2() && mouseY >= hit.y1() && mouseY < hit.y2()) {
                this.openedId = hit.id();
                this.textScroll = 0;
                this.lastRequestMillis = 0L;
                return true;
            }
        }
        return false;
    }

    boolean mouseScrolled(double delta) {
        if (this.openedId >= 0) {
            this.textScroll = Mth.clamp(this.textScroll - delta * 12, 0.0, this.textMax);
        } else {
            this.listScroll = Mth.clamp(this.listScroll - delta * 12, 0.0, this.listMax);
        }
        return true;
    }

    /** Возврат на список при смене вкладки. */
    void reset() {
        this.openedId = -1L;
    }
}
