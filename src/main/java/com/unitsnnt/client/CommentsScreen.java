package com.unitsnnt.client;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.social.Publication;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Окно комментариев: над каждым комментарием ник автора (клик открывает его профиль во вкладке «Лидеры»),
 * внизу поле ввода (до 1000 символов).
 */
public final class CommentsScreen extends DialogScreen {

    private record NickHit(UUID id, int x1, int y1, int x2, int y2) {
    }

    private static final int COLOR_NICK = 0xFFFFD84A;
    private static final long REFRESH_MILLIS = 1500L;

    private final MainMenuScreen menu;
    private final long publicationId;

    private MultiLineEditBox inputBox;
    private String savedInput = "";
    private double scroll;
    private int maxScroll;
    private long lastRequestMillis;
    private boolean scrollToEnd;
    private int lastCommentCount = -1;

    private final List<NickHit> nickHits = new ArrayList<>();

    public CommentsScreen(MainMenuScreen menu, long publicationId) {
        super(Component.literal("Комментарии"), menu);
        this.menu = menu;
        this.publicationId = publicationId;
    }

    @Override
    protected int preferredWidth() {
        return 300;
    }

    @Override
    protected int preferredHeight() {
        return 232;
    }

    @Override
    protected void buildDialog() {
        if (this.inputBox != null) {
            this.savedInput = this.inputBox.getValue();
        }
        int left = this.dialogX + 10;
        int width = this.dialogW - 20;

        this.inputBox = register(new MultiLineEditBox(this.font, left, this.dialogY + this.dialogH - 66, width, 36,
                Component.literal("Ваш комментарий"), Component.empty()));
        this.inputBox.setCharacterLimit(Publication.MAX_COMMENT);
        this.inputBox.setValue(this.savedInput);

        int buttonW = (width - 4) / 2;
        int buttonY = this.dialogY + this.dialogH - 26;
        register(new StyledButton(left, buttonY, buttonW, 20, Component.literal("Закрыть"),
                button -> this.onClose(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        register(new StyledButton(left + buttonW + 4, buttonY, buttonW, 20, Component.literal("Отправить"),
                button -> send(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private void send() {
        String text = this.inputBox.getValue().trim();
        if (text.isEmpty()) {
            ClientData.showMessage("Введите текст комментария.", false);
            return;
        }
        QuestNetwork.CHANNEL.sendToServer(new Packets.CommentPacket(this.publicationId, text));
        this.inputBox.setValue("");
        this.scrollToEnd = true;
    }

    /** Запрашивает комментарии, если их ещё нет или их число изменилось. */
    private void refreshIfNeeded() {
        Packets.PublicationDetailPacket detail = ClientData.detail(this.publicationId);
        Packets.Summary summary = ClientData.publication(this.publicationId);
        boolean stale = detail == null || (summary != null && summary.comments() != detail.comments().size());
        long now = System.currentTimeMillis();
        if (stale && now - this.lastRequestMillis > REFRESH_MILLIS) {
            this.lastRequestMillis = now;
            QuestNetwork.CHANNEL.sendToServer(new Packets.DetailRequestPacket(this.publicationId));
        }
    }

    @Override
    protected void renderContent(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        refreshIfNeeded();
        this.nickHits.clear();

        Packets.PublicationDetailPacket detail = ClientData.detail(this.publicationId);
        int count = detail == null ? 0 : detail.comments().size();
        graphics.drawCenteredString(this.font, "Комментарии (" + count + ")", this.dialogX + this.dialogW / 2,
                this.dialogY + 8, COLOR_TEXT);

        int left = this.dialogX + 10;
        int top = this.dialogY + 22;
        int right = this.dialogX + this.dialogW - 10;
        int bottom = this.dialogY + this.dialogH - 72;
        int textWidth = right - left - 8;

        if (detail == null) {
            graphics.drawCenteredString(this.font, "Загрузка...", this.dialogX + this.dialogW / 2,
                    (top + bottom) / 2 - 4, COLOR_GRAY);
        } else if (detail.comments().isEmpty()) {
            graphics.drawCenteredString(this.font, "Комментариев пока нет", this.dialogX + this.dialogW / 2,
                    (top + bottom) / 2 - 4, COLOR_GRAY);
        } else {
            drawComments(graphics, detail, left, top, right, bottom, textWidth, mouseX, mouseY);
        }

        renderWidgets(graphics, mouseX, mouseY, partialTick);
    }

    private void drawComments(GuiGraphics graphics, Packets.PublicationDetailPacket detail, int left, int top,
                              int right, int bottom, int textWidth, int mouseX, int mouseY) {
        int lineHeight = this.font.lineHeight;
        SimpleDateFormat format = new SimpleDateFormat("dd.MM HH:mm");

        List<List<FormattedCharSequence>> bodies = new ArrayList<>();
        int total = 0;
        for (Packets.CommentView comment : detail.comments()) {
            List<FormattedCharSequence> lines = this.font.split(Component.literal(comment.text()), textWidth);
            bodies.add(lines);
            total += lineHeight + lines.size() * lineHeight + 6;
        }

        int viewHeight = bottom - top;
        this.maxScroll = Math.max(0, total - viewHeight);
        if (this.scrollToEnd && detail.comments().size() != this.lastCommentCount) {
            this.scroll = this.maxScroll;
            this.scrollToEnd = false;
        }
        this.lastCommentCount = detail.comments().size();
        this.scroll = Mth.clamp(this.scroll, 0.0, this.maxScroll);

        graphics.enableScissor(left, top, right, bottom);
        int y = top - (int) this.scroll;
        for (int index = 0; index < detail.comments().size(); index++) {
            Packets.CommentView comment = detail.comments().get(index);

            // Ник над комментарием; клик открывает профиль.
            String nick = comment.authorName();
            int nickWidth = this.font.width(nick);
            boolean hovered = mouseX >= left && mouseX < left + nickWidth && mouseY >= Math.max(y, top)
                    && mouseY < Math.min(y + lineHeight, bottom);
            graphics.drawString(this.font, hovered ? "§n" + nick : nick, left, y, COLOR_NICK, true);
            graphics.drawString(this.font, format.format(new Date(comment.time())),
                    left + nickWidth + 6, y, 0xFF8FA396, false);
            if (y + lineHeight > top && y < bottom) {
                this.nickHits.add(new NickHit(comment.authorId(), left, Math.max(y, top),
                        left + nickWidth, Math.min(y + lineHeight, bottom)));
            }
            y += lineHeight;

            for (FormattedCharSequence line : bodies.get(index)) {
                graphics.drawString(this.font, line, left, y, COLOR_TEXT, true);
                y += lineHeight;
            }
            y += 6;
        }
        graphics.disableScissor();

        if (this.maxScroll > 0) {
            int thumbHeight = Math.max(16, viewHeight * viewHeight / total);
            int thumbTop = top + (int) ((viewHeight - thumbHeight) * (this.scroll / this.maxScroll));
            graphics.fill(right - 3, top, right, bottom, 0x40FFFFFF);
            graphics.fill(right - 3, thumbTop, right, thumbTop + thumbHeight, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0) {
            for (NickHit hit : this.nickHits) {
                if (mouseX >= hit.x1() && mouseX < hit.x2() && mouseY >= hit.y1() && mouseY < hit.y2()) {
                    // Возвращаемся в меню и открываем профиль во вкладке «Лидеры».
                    this.menu.openProfile(hit.id());
                    this.minecraft.setScreen(this.menu);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (super.mouseScrolled(mouseX, mouseY, delta)) {
            return true;
        }
        this.scroll = Mth.clamp(this.scroll - delta * 12, 0.0, this.maxScroll);
        return true;
    }
}
