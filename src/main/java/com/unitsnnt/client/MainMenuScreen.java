package com.unitsnnt.client;

import com.unitsnnt.network.AcceptQuestPacket;
import com.unitsnnt.network.BuyPacket;
import com.unitsnnt.network.CollectQuestPacket;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.PlayerDataPacket;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.quest.QuestDefinition;
import com.unitsnnt.quest.QuestRequirement;
import com.unitsnnt.shop.ShopListing;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Главное окно мода: слева вертикальные вкладки «Магазин» и «Квесты», внизу баланс, перевод и
 * (для креатива) значок «+» для добавления товара или задания.
 *
 * <p>Магазин: слева 3/5 — ассортимент (5 товаров в ряд, ряд = 1/5 высоты, под иконкой цена),
 * справа 2/5 — панель покупки, которая появляется при выборе товара. Квесты: список заданий,
 * клик открывает окно с кнопкой «Принять» или «Сбор». Данные берутся из {@link ClientData},
 * а действия уходят на сервер, который всё проверяет.</p>
 */
public final class MainMenuScreen extends Screen {

    private enum Tab {
        SHOP,
        QUESTS,
        PUBLICATIONS,
        LEADERS,
        UPGRADES
    }

    private record QuestHit(String id, int x1, int y1, int x2, int y2) {
    }

    private record ShopHit(long id, int x1, int y1, int x2, int y2) {
    }

    private static final int MAX_WINDOW_WIDTH = GuiAssets.BASE_WINDOW_WIDTH;
    private static final int MAX_WINDOW_HEIGHT = GuiAssets.BASE_WINDOW_HEIGHT;
    private static final int STATUS_HEIGHT = 14;
    private static final int GRID_COLUMNS = 5;
    private static final int GRID_ROWS_VISIBLE = 5;

    private static final int CARD_PADDING = 5;
    private static final int CARD_GAP = 4;
    private static final int LINE_GAP = 3;
    private static final int ACCENT_WIDTH = 2;
    private static final int ICON_COLUMN = 20;
    private static final int STATUS_COLUMN_WIDTH = 64;
    private static final int SCROLLBAR_WIDTH = 4;
    private static final int SCROLL_STEP = 12;
    private static final long CLICK_COOLDOWN_MILLIS = 250L;
    private static final float POPUP_Z = 200f;

    private static final int COLOR_BORDER = 0xFF2E8B4F;
    private static final int COLOR_POPUP_BORDER = 0xFF55C27D;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_GRAY = 0xFFB5C4BA;
    private static final int COLOR_DIM_TEXT = 0xFF8FA396;
    private static final int COLOR_GOLD = 0xFFFFD84A;
    private static final int COLOR_GREEN = 0xFF55FF55;
    private static final int COLOR_RED = 0xFFFF5555;
    private static final int COLOR_ACTIVE = 0xFFFFAA00;
    private static final int COLOR_AVAILABLE = 0xFF7FE8FF;
    private static final int COLOR_CARD = 0x30FFFFFF;
    private static final int COLOR_CARD_HOVER = 0x50FFFFFF;
    private static final int COLOR_CARD_DONE = 0x18FFFFFF;

    /** Ползунок количества: от 1 до максимума, который помещается в один слот. */
    private static final class QuantitySlider extends AbstractSliderButton {

        private int max = 1;
        private int quantity = 1;

        QuantitySlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), 0.0);
            updateMessage();
        }

        void configure(int newMax, int newQuantity) {
            this.max = Math.max(1, newMax);
            this.quantity = Mth.clamp(newQuantity, 1, this.max);
            this.value = this.max > 1 ? (this.quantity - 1) / (double) (this.max - 1) : 0.0;
            updateMessage();
        }

        int quantity() {
            return this.quantity;
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal("Количество: " + this.quantity));
        }

        @Override
        protected void applyValue() {
            this.quantity = 1 + (int) Math.round(this.value * (this.max - 1));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            boolean track = GuiAssets.draw(graphics, GuiAssets.Element.SLIDER,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
            if (!track) {
                super.renderWidget(graphics, mouseX, mouseY, partialTick);
                return;
            }
            int handleX = this.getX() + (int) (this.value * (this.getWidth() - 8));
            if (!GuiAssets.draw(graphics, GuiAssets.Element.SLIDER_HANDLE, handleX, this.getY(), 8, this.getHeight())) {
                graphics.fill(handleX, this.getY(), handleX + 8, this.getY() + this.getHeight(), 0xFF7FB892);
            }
            graphics.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font, this.getMessage(),
                    this.getX() + this.getWidth() / 2, this.getY() + (this.getHeight() - 8) / 2, 0xFFFFFFFF);
        }
    }

    /** null — стартовый экран хаба: слева вкладки, справа прыгающие точки. */
    private Tab tab;
    private String popupQuestId = "";
    private boolean questPopup;
    private long selectedListingId = -1L;
    private long sliderListingId = -1L;

    private StyledButton tabShop;
    private StyledButton tabQuests;
    private StyledButton tabPublications;
    private StyledButton tabLeaders;
    private StyledButton questRuleButton;
    private StyledButton tabUpgrades;
    private StyledButton questMainButton;
    private StyledButton questSideButton;
    private StyledButton popupDelete;
    /** Подраздел квестов: true — «Основные», false — «Побочные». */
    private boolean questMain = true;
    private StyledButton createButton;
    private StyledButton buyButton;
    private StyledButton popupAction;
    private StyledButton popupClose;
    private QuantitySlider slider;

    private final PublicationsTab publications = new PublicationsTab(this);
    private final LeadersTab leaders = new LeadersTab(this);
    private final UpgradesTab upgrades = new UpgradesTab(this);

    // окно и области
    private int windowX;
    private int windowY;
    private int windowW;
    private int windowH;
    private int sidebarW;
    private int contentX;
    private int contentY;
    private int contentW;
    private int contentH;
    // магазин
    private int gridW;
    private int cellW;
    private int rowH;
    private int panelX;
    private int panelW;
    private int previewH;
    private int lowerTop;
    private int sliderY;
    private int descTop;
    private int descBottom;
    // окно задания
    private int popupX;
    private int popupY;
    private int popupW;
    private int popupH;

    private double questScroll;
    private int questMax;
    private double shopScroll;
    private int shopMax;
    private double descScroll;
    private int descMax;
    private double popupScroll;
    private int popupMax;
    private long clickLockUntil;

    private final List<QuestHit> questHits = new ArrayList<>();
    private final List<ShopHit> shopHits = new ArrayList<>();
    private List<Component> pendingTooltip;

    public MainMenuScreen() {
        super(Component.literal("Квесты и экономика"));
    }

    // =====================================================================================
    // Инициализация
    // =====================================================================================

    @Override
    protected void init() {
        GuiAssets.refresh();

        this.windowW = Math.min(MAX_WINDOW_WIDTH, this.width - 16);
        this.windowH = Math.min(MAX_WINDOW_HEIGHT, this.height - 16);
        this.windowX = GuiUtil.windowLeft(this.width, this.windowW);
        this.windowY = (this.height - this.windowH) / 2;
        this.sidebarW = Math.round(this.windowW * 0.18f);

        int tabW = this.sidebarW - 12;
        this.tabShop = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + 10, tabW, 24,
                Component.literal("Магазин"), button -> selectTab(Tab.SHOP),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.tabQuests = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + 38, tabW, 24,
                Component.literal("Квесты"), button -> selectTab(Tab.QUESTS),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.tabPublications = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + 66, tabW, 24,
                Component.literal("Публикации"), button -> selectTab(Tab.PUBLICATIONS),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.tabLeaders = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + 94, tabW, 24,
                Component.literal("Лидеры"), button -> selectTab(Tab.LEADERS),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.tabUpgrades = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + 122, tabW, 24,
                Component.literal("Улучшения"), button -> selectTab(Tab.UPGRADES),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.createButton = this.addWidget(new StyledButton(this.windowX + 6, this.windowY + this.windowH - 24,
                16, 16, Component.literal("+"), button -> openCreateDialog(),
                GuiAssets.Element.CREATE_BUTTON, GuiAssets.Element.CREATE_BUTTON));

        this.contentX = this.windowX + this.sidebarW + 6;
        this.contentY = this.windowY + 8;
        this.contentW = this.windowW - this.sidebarW - 14;
        this.contentH = this.windowH - 8 - STATUS_HEIGHT - 6;

        this.publications.init(this.contentX, this.contentY, this.contentW, this.contentH);
        this.leaders.init(this.contentX, this.contentY, this.contentW, this.contentH);
        this.upgrades.init(this.contentX, this.contentY, this.contentW, this.contentH);
        this.questMainButton = this.addWidget(new StyledButton(this.contentX, this.contentY, 100, 18,
                Component.literal("Основные"), button -> selectQuestCategory(true),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.questSideButton = this.addWidget(new StyledButton(this.contentX + 104, this.contentY, 100, 18,
                Component.literal("Побочные"), button -> selectQuestCategory(false),
                GuiAssets.Element.TAB, GuiAssets.Element.TAB_SELECTED));
        this.questRuleButton = this.addWidget(new StyledButton(this.contentX, this.contentY + this.contentH - 18,
                170, 18, Component.empty(), button -> toggleQuestRule(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));

        // Магазин: слева 3/5 ассортимент, справа панель покупки.
        this.gridW = this.contentW * 3 / 5;
        this.cellW = this.gridW / GRID_COLUMNS;
        this.rowH = this.contentH / GRID_ROWS_VISIBLE;
        this.panelX = this.contentX + this.gridW + 4;
        this.panelW = this.contentW - this.gridW - 4;
        this.previewH = this.contentH * 2 / 5;

        this.lowerTop = this.contentY + this.previewH + 6;
        this.sliderY = this.lowerTop + 36;
        this.descTop = this.lowerTop + 58;
        this.descBottom = this.contentY + this.contentH - 28;

        this.slider = this.addWidget(new QuantitySlider(this.panelX + 6, this.sliderY, this.panelW - 12, 16));
        this.buyButton = this.addWidget(new StyledButton(this.panelX + 6, this.contentY + this.contentH - 22,
                this.panelW - 12, 18, Component.literal("Купить"), button -> onBuy(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.sliderListingId = -1L;

        // Окно задания по центру области содержимого.
        this.popupW = Math.min(this.contentW - 10, 270);
        this.popupH = Math.min(this.contentH, 200);
        this.popupX = this.contentX + (this.contentW - this.popupW) / 2;
        this.popupY = this.contentY + (this.contentH - this.popupH) / 2;

        int buttonW = (this.popupW - 24 - 4) / 2;
        int buttonY = this.popupY + this.popupH - 28;
        this.popupAction = this.addWidget(new StyledButton(this.popupX + 12, buttonY, buttonW, 20, Component.empty(),
                button -> onPopupAction(), GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.popupClose = this.addWidget(new StyledButton(this.popupX + 12 + buttonW + 4, buttonY, buttonW, 20,
                Component.literal("Закрыть"), button -> this.questPopup = false,
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
        this.popupDelete = this.addWidget(new StyledButton(this.popupX + 12, this.popupY + this.popupH - 50,
                this.popupW - 24, 14, Component.literal("Удалить квест"), button -> deleteQuest(),
                GuiAssets.Element.BUTTON, GuiAssets.Element.BUTTON_DISABLED));
    }

    private void selectTab(Tab newTab) {
        this.tab = newTab;
        this.publications.reset();
        this.leaders.reset();
    }

    /** Нужно вкладкам для регистрации своих виджетов в этом экране. */
    public <T extends AbstractWidget> T register(T widget) {
        return this.addWidget(widget);
    }

    /** Открывает диалог поверх меню. */
    public void showDialog(Screen dialog) {
        this.minecraft.setScreen(dialog);
    }

    /** Открывает профиль игрока во вкладке «Лидеры» (даже если игрока нет в списке). */
    public void openProfile(UUID id) {
        this.tab = Tab.LEADERS;
        this.questPopup = false;
        this.leaders.openProfile(id);
    }

    private void selectQuestCategory(boolean main) {
        this.questMain = main;
        this.questScroll = 0;
    }

    /** Показывает подсказку в конце кадра (для вкладок). */
    public void setTooltip(List<Component> lines) {
        this.pendingTooltip = lines;
    }

    /** Удаление квеста (только OP / креатив): сначала подтверждение. */
    private void deleteQuest() {
        if (!GuiUtil.isAdmin() || this.popupQuestId.isEmpty()) {
            return;
        }
        final String id = this.popupQuestId;
        showDialog(new ConfirmScreen(this, "Точно удалить квест?", () -> {
            QuestNetwork.CHANNEL.sendToServer(new Packets.DeleteQuestPacket(id));
            this.questPopup = false;
        }));
    }

    private void toggleQuestRule() {
        if (GuiUtil.isAdmin() && lockClicks()) {
            QuestNetwork.CHANNEL.sendToServer(new Packets.QuestRulePacket(!ClientData.questsEnabled()));
        }
    }

    private boolean isCreative() {
        return this.minecraft != null && this.minecraft.player != null && this.minecraft.player.isCreative();
    }

    private void openCreateDialog() {
        if (!isCreative()) {
            return;
        }
        if (this.tab == Tab.SHOP) {
            this.minecraft.setScreen(new PublishItemScreen(this));
        } else {
            this.minecraft.setScreen(new CreateQuestScreen(this));
        }
    }

    private ShopListing selectedListing() {
        return this.selectedListingId < 0 ? null : ClientData.shopListing(this.selectedListingId);
    }

    // =====================================================================================
    // Действия
    // =====================================================================================

    private boolean lockClicks() {
        long now = System.currentTimeMillis();
        if (now < this.clickLockUntil) {
            return false;
        }
        this.clickLockUntil = now + CLICK_COOLDOWN_MILLIS;
        return true;
    }

    private void onPopupAction() {
        if (!lockClicks() || !this.questPopup) {
            return;
        }
        ClientData.Status status = ClientData.status(this.popupQuestId);
        if (status == ClientData.Status.ACTIVE) {
            QuestNetwork.CHANNEL.sendToServer(new CollectQuestPacket(this.popupQuestId));
        } else if (status == ClientData.Status.AVAILABLE) {
            QuestNetwork.CHANNEL.sendToServer(new AcceptQuestPacket(this.popupQuestId));
        }
    }

    private void onBuy() {
        ShopListing listing = selectedListing();
        if (listing == null || !lockClicks()) {
            return;
        }
        QuestNetwork.CHANNEL.sendToServer(new BuyPacket(listing.id(), this.slider.quantity()));
    }

    // =====================================================================================
    // Состояние виджетов
    // =====================================================================================

    private void updateWidgetStates() {
        boolean modal = this.questPopup;

        boolean questsVisible = ClientData.questsVisible();
        this.tabShop.active = !modal && this.tab != Tab.SHOP;
        this.tabQuests.active = !modal && this.tab != Tab.QUESTS && questsVisible;
        this.tabPublications.active = !modal && this.tab != Tab.PUBLICATIONS;
        this.tabLeaders.active = !modal && this.tab != Tab.LEADERS;
        this.tabUpgrades.active = !modal && this.tab != Tab.UPGRADES;

        boolean questHeader = this.tab == Tab.QUESTS && questsVisible;
        this.questMainButton.visible = questHeader;
        this.questSideButton.visible = questHeader;
        this.questMainButton.active = !modal && !this.questMain;
        this.questSideButton.active = !modal && this.questMain;
        if (!questsVisible && this.tab == Tab.QUESTS) {
            this.questPopup = false;
        }

        // «+» для товара и задания — только в креативе и только на этих вкладках.
        this.createButton.visible = isCreative() && (this.tab == Tab.SHOP || this.tab == Tab.QUESTS);
        this.createButton.active = !modal;

        this.questRuleButton.visible = this.tab == Tab.QUESTS && GuiUtil.isAdmin();
        this.questRuleButton.active = !modal;
        this.questRuleButton.setMessage(Component.literal(
                "Квесты для всех: " + (ClientData.questsEnabled() ? "Вкл" : "Выкл")));

        this.publications.updateWidgets(this.tab == Tab.PUBLICATIONS && !modal);
        this.leaders.updateWidgets(this.tab == Tab.LEADERS && !modal);

        // --- панель покупки ---
        ShopListing selected = selectedListing();
        boolean showPurchase = this.tab == Tab.SHOP && selected != null;
        this.buyButton.visible = showPurchase;
        this.slider.visible = showPurchase && selected.maxQuantity() > 1;
        if (showPurchase) {
            if (this.sliderListingId != selected.id()) {
                this.slider.configure(selected.maxQuantity(), 1);
                this.sliderListingId = selected.id();
                this.descScroll = 0;
            }
            long total = selected.price() * this.slider.quantity();
            this.buyButton.active = ClientData.balance() >= total;
        }

        // --- окно задания ---
        boolean actionVisible = false;
        if (this.questPopup) {
            QuestDefinition quest = ClientData.definition(this.popupQuestId);
            if (quest == null) {
                this.questPopup = false;
            } else {
                ClientData.Status status = ClientData.status(this.popupQuestId);
                if (status == ClientData.Status.ACTIVE) {
                    this.popupAction.setMessage(Component.literal("Сбор"));
                    actionVisible = true;
                } else if (status == ClientData.Status.AVAILABLE) {
                    this.popupAction.setMessage(Component.literal("Принять"));
                    actionVisible = true;
                }
            }
        }
        this.popupAction.visible = actionVisible;
        this.popupClose.visible = this.questPopup;
        this.popupDelete.visible = this.questPopup && GuiUtil.isAdmin();

        int buttonW = (this.popupW - 24 - 4) / 2;
        this.popupClose.setX(actionVisible
                ? this.popupX + 12 + buttonW + 4
                : this.popupX + (this.popupW - buttonW) / 2);
    }

    // =====================================================================================
    // Отрисовка
    // =====================================================================================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        updateWidgetStates();
        this.pendingTooltip = null;

        // Модель игрока всегда в правом нижнем углу, на заднем плане (в «Улучшениях» она в центре вкладки).
        if (this.tab != Tab.UPGRADES) {
            GuiUtil.drawPlayerModel(graphics, this.width - GuiUtil.MODEL_COLUMN / 2 - 6, this.height - 8, 34,
                    mouseX, mouseY);
        }

        int hoverX = this.questPopup ? -1 : mouseX;
        int hoverY = this.questPopup ? -1 : mouseY;

        // Весь интерфейс хаба поднят над моделью, чтобы она оставалась позади.
        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, 100f);
        drawWindow(graphics);
        BackgroundFx.render(graphics, this.windowX, this.windowY, this.windowW, this.windowH, false);
        drawSidebar(graphics, hoverX, hoverY, partialTick);
        if (this.tab == null) {
            // Стартовый экран: только панель вкладок, фон и анимация ожидания.
            BouncingDots.render(graphics, this.contentX + this.contentW / 2, this.contentY + this.contentH / 2, 2);
        } else if (this.tab == Tab.SHOP) {
            drawShop(graphics, hoverX, hoverY, partialTick);
        } else if (this.tab == Tab.QUESTS) {
            this.questMainButton.render(graphics, hoverX, hoverY, partialTick);
            this.questSideButton.render(graphics, hoverX, hoverY, partialTick);
            drawQuestList(graphics, hoverX, hoverY);
            this.questRuleButton.render(graphics, hoverX, hoverY, partialTick);
        } else if (this.tab == Tab.PUBLICATIONS) {
            this.publications.render(graphics, this.font, hoverX, hoverY, partialTick);
        } else if (this.tab == Tab.LEADERS) {
            this.leaders.render(graphics, this.font, hoverX, hoverY, partialTick);
        } else {
            this.upgrades.render(graphics, this.font, hoverX, hoverY);
        }
        drawStatusLine(graphics);

        if (this.questPopup) {
            drawQuestPopup(graphics, mouseX, mouseY, partialTick);
        }
        graphics.pose().popPose();

        if (!this.questPopup && this.pendingTooltip != null) {
            graphics.renderComponentTooltip(this.font, this.pendingTooltip, mouseX, mouseY);
        }
    }

    private void drawWindow(GuiGraphics graphics) {
        graphics.fill(this.windowX - 1, this.windowY - 1, this.windowX + this.windowW + 1,
                this.windowY + this.windowH + 1, COLOR_BORDER);
        if (!GuiAssets.draw(graphics, GuiAssets.Element.WINDOW, this.windowX, this.windowY,
                this.windowW, this.windowH)) {
            graphics.fill(this.windowX, this.windowY, this.windowX + this.windowW, this.windowY + this.windowH,
                    QuestHudConfig.mainBackgroundColor());
        }
    }

    private void drawSidebar(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (!GuiAssets.draw(graphics, GuiAssets.Element.SIDEBAR, this.windowX, this.windowY,
                this.sidebarW, this.windowH)) {
            graphics.fill(this.windowX, this.windowY, this.windowX + this.sidebarW, this.windowY + this.windowH,
                    0x40000000);
            graphics.fill(this.windowX + this.sidebarW - 1, this.windowY + 4, this.windowX + this.sidebarW,
                    this.windowY + this.windowH - 4, 0x802E8B4F);
        }

        this.tabShop.render(graphics, mouseX, mouseY, partialTick);
        this.tabQuests.render(graphics, mouseX, mouseY, partialTick);
        this.tabPublications.render(graphics, mouseX, mouseY, partialTick);
        this.tabLeaders.render(graphics, mouseX, mouseY, partialTick);
        this.tabUpgrades.render(graphics, mouseX, mouseY, partialTick);

        // Виджет баланса (виден на обеих вкладках)
        int balanceY = this.windowY + this.windowH - 84;
        graphics.drawString(this.font, "Баланс", this.windowX + 8, balanceY, COLOR_GRAY, true);
        GuiUtil.drawCurrencyIcon(graphics, this.windowX + 8, balanceY + 12, 10);
        long balance = ClientData.balance();
        String full = Long.toString(balance);
        int available = this.sidebarW - 8 - 14 - 6;
        String text = this.font.width(full) <= available ? full : GuiUtil.compact(balance);
        graphics.drawString(this.font, text, this.windowX + 8 + 14, balanceY + 13, COLOR_GOLD, true);

        this.createButton.render(graphics, mouseX, mouseY, partialTick);
        if (this.createButton.visible && this.createButton.isMouseOver(mouseX, mouseY)) {
            this.pendingTooltip = List.of(Component.literal(
                    this.tab == Tab.SHOP ? "Добавить товар в магазин" : "Создать задание"));
        }
    }

    private void drawStatusLine(GuiGraphics graphics) {
        String message = ClientData.currentMessage();
        if (message.isEmpty()) {
            return;
        }
        String text = this.font.plainSubstrByWidth(message, this.contentW);
        graphics.drawCenteredString(this.font, text, this.contentX + this.contentW / 2,
                this.windowY + this.windowH - STATUS_HEIGHT - 1,
                ClientData.currentMessageSuccess() ? COLOR_GREEN : COLOR_RED);
    }

    // ------------------------------------------------------------------ вкладка «Магазин»

    private void drawShop(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.shopHits.clear();
        List<ShopListing> listings = ClientData.shop();

        if (listings.isEmpty()) {
            this.shopMax = 0;
            this.shopScroll = 0;
            graphics.drawCenteredString(this.font, "Магазин пока пуст",
                    this.contentX + this.gridW / 2, this.contentY + this.contentH / 2 - 4, COLOR_DIM_TEXT);
        } else {
            drawAssortment(graphics, listings, mouseX, mouseY);
        }

        ShopListing selected = selectedListing();
        if (selected != null) {
            drawPurchasePanel(graphics, selected, mouseX, mouseY, partialTick);
        }
    }

    private void drawAssortment(GuiGraphics graphics, List<ShopListing> listings, int mouseX, int mouseY) {
        int rows = (listings.size() + GRID_COLUMNS - 1) / GRID_COLUMNS;
        int totalHeight = rows * this.rowH;
        this.shopMax = Math.max(0, totalHeight - this.contentH);
        this.shopScroll = Mth.clamp(this.shopScroll, 0.0, this.shopMax);

        graphics.enableScissor(this.contentX, this.contentY, this.contentX + this.gridW, this.contentY + this.contentH);
        for (int index = 0; index < listings.size(); index++) {
            ShopListing listing = listings.get(index);
            int x = this.contentX + (index % GRID_COLUMNS) * this.cellW;
            int y = this.contentY + (index / GRID_COLUMNS) * this.rowH - (int) this.shopScroll;
            if (y + this.rowH <= this.contentY || y >= this.contentY + this.contentH) {
                continue;
            }
            int top = Math.max(y, this.contentY);
            int bottom = Math.min(y + this.rowH, this.contentY + this.contentH);
            boolean selected = listing.id() == this.selectedListingId;
            boolean hovered = mouseX >= x && mouseX < x + this.cellW && mouseY >= top && mouseY < bottom;

            GuiAssets.Element element = selected ? GuiAssets.Element.SHOP_SLOT_SELECTED : GuiAssets.Element.SHOP_SLOT;
            if (GuiAssets.draw(graphics, element, x, y, this.cellW, this.rowH)) {
                if (hovered) {
                    graphics.fill(x, y, x + this.cellW, y + this.rowH, 0x22FFFFFF);
                }
            } else {
                graphics.fill(x + 1, y + 1, x + this.cellW - 1, y + this.rowH - 1,
                        hovered ? COLOR_CARD_HOVER : COLOR_CARD);
                if (selected) {
                    graphics.fill(x + 1, y + 1, x + this.cellW - 1, y + 2, COLOR_GOLD);
                    graphics.fill(x + 1, y + this.rowH - 2, x + this.cellW - 1, y + this.rowH - 1, COLOR_GOLD);
                    graphics.fill(x + 1, y + 1, x + 2, y + this.rowH - 1, COLOR_GOLD);
                    graphics.fill(x + this.cellW - 2, y + 1, x + this.cellW - 1, y + this.rowH - 1, COLOR_GOLD);
                }
            }

            // Иконка сверху (крупнее обычной), цена снизу.
            graphics.pose().pushPose();
            graphics.pose().translate(x + (this.cellW - 24) / 2f, y + 5f, 0f);
            graphics.pose().scale(1.5f, 1.5f, 1f);
            graphics.renderItem(listing.stack(), 0, 0);
            graphics.pose().popPose();

            String priceText = GuiUtil.compact(listing.price());
            int priceWidth = this.font.width(priceText) + 9;
            int priceX = x + (this.cellW - priceWidth) / 2;
            int priceY = y + this.rowH - 13;
            GuiUtil.drawCurrencyIcon(graphics, priceX, priceY, 7);
            graphics.drawString(this.font, priceText, priceX + 9, priceY, COLOR_GOLD, true);

            if (bottom > top) {
                this.shopHits.add(new ShopHit(listing.id(), x, top, x + this.cellW, bottom));
            }
            if (hovered && this.minecraft.player != null) {
                List<Component> lines = new ArrayList<>(
                        listing.stack().getTooltipLines(this.minecraft.player, TooltipFlag.Default.NORMAL));
                lines.add(Component.literal("Цена: " + listing.price()).withStyle(ChatFormatting.GOLD));
                this.pendingTooltip = lines;
            }
        }
        graphics.disableScissor();

        if (this.shopMax > 0) {
            int barLeft = this.contentX + this.gridW - 3;
            int thumbHeight = Math.max(16, this.contentH * this.contentH / totalHeight);
            int thumbTop = this.contentY + (int) ((this.contentH - thumbHeight) * (this.shopScroll / this.shopMax));
            graphics.fill(barLeft, this.contentY, barLeft + 3, this.contentY + this.contentH, 0x40FFFFFF);
            graphics.fill(barLeft, thumbTop, barLeft + 3, thumbTop + thumbHeight, 0xFFAAAAAA);
        }
    }

    private void drawPurchasePanel(GuiGraphics graphics, ShopListing listing, int mouseX, int mouseY,
                                   float partialTick) {
        int panelBottom = this.contentY + this.contentH;
        if (!GuiAssets.draw(graphics, GuiAssets.Element.PURCHASE_PANEL, this.panelX, this.contentY,
                this.panelW, this.contentH)) {
            graphics.fill(this.panelX - 1, this.contentY - 1, this.panelX + this.panelW + 1, panelBottom + 1, 0xFF14522B);
            graphics.fill(this.panelX, this.contentY, this.panelX + this.panelW, panelBottom, 0x40000000);
        }

        // Верхние 2/5 — предмет на чуть более тёмном фоне.
        if (!GuiAssets.draw(graphics, GuiAssets.Element.PURCHASE_PREVIEW, this.panelX, this.contentY,
                this.panelW, this.previewH)) {
            graphics.fill(this.panelX, this.contentY, this.panelX + this.panelW, this.contentY + this.previewH,
                    0x66000000);
        }
        float scale = Math.min(this.panelW, this.previewH) / 16f * 0.62f;
        float itemX = this.panelX + (this.panelW - 16 * scale) / 2f;
        float itemY = this.contentY + (this.previewH - 16 * scale) / 2f;
        graphics.pose().pushPose();
        graphics.pose().translate(itemX, itemY, 0f);
        graphics.pose().scale(scale, scale, 1f);
        graphics.renderItem(listing.stack(), 0, 0);
        graphics.pose().popPose();

        // Нижние 3/5: название, цена, количество, описание.
        int textX = this.panelX + 6;
        int textW = this.panelW - 12;
        List<FormattedCharSequence> nameLines = this.font.split(listing.stack().getHoverName(), textW);
        for (int index = 0; index < Math.min(2, nameLines.size()); index++) {
            graphics.drawString(this.font, nameLines.get(index), textX, this.lowerTop + index * this.font.lineHeight,
                    COLOR_TEXT, true);
        }

        int quantity = this.slider.visible ? this.slider.quantity() : 1;
        long total = listing.price() * quantity;
        boolean affordable = ClientData.balance() >= total;
        String priceText = "Цена: " + total;
        graphics.drawString(this.font, priceText, textX, this.lowerTop + 22, affordable ? COLOR_GOLD : COLOR_RED, true);
        GuiUtil.drawCurrencyIcon(graphics, textX + this.font.width(priceText) + 4, this.lowerTop + 22, 8);

        if (this.slider.visible) {
            this.slider.render(graphics, mouseX, mouseY, partialTick);
        } else {
            graphics.drawString(this.font, "Количество: 1", textX, this.sliderY + 4, COLOR_GRAY, true);
        }

        drawDescription(graphics, listing, textX, textW);
        this.buyButton.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawDescription(GuiGraphics graphics, ShopListing listing, int textX, int textW) {
        List<FormattedCharSequence> lines = wrap(listing.description(), textW);
        int viewHeight = this.descBottom - this.descTop;
        this.descMax = Math.max(0, lines.size() * this.font.lineHeight - viewHeight);
        this.descScroll = Mth.clamp(this.descScroll, 0.0, this.descMax);

        graphics.enableScissor(textX, this.descTop, textX + textW, this.descBottom);
        int y = this.descTop - (int) this.descScroll;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(this.font, line, textX, y, COLOR_GRAY, true);
            y += this.font.lineHeight;
        }
        graphics.disableScissor();
    }

    // ------------------------------------------------------------------ вкладка «Квесты»

    private List<QuestDefinition> sortedQuests() {
        List<QuestDefinition> result = new ArrayList<>();
        for (PlayerDataPacket.ActiveEntry entry : ClientData.active()) {
            QuestDefinition quest = ClientData.definition(entry.id());
            if (quest != null && quest.main() == this.questMain) {
                result.add(quest);
            }
        }
        for (QuestDefinition quest : ClientData.definitions()) {
            if (quest.main() == this.questMain && ClientData.status(quest.id()) == ClientData.Status.AVAILABLE) {
                result.add(quest);
            }
        }
        for (QuestDefinition quest : ClientData.definitions()) {
            if (quest.main() == this.questMain && ClientData.status(quest.id()) == ClientData.Status.COMPLETED) {
                result.add(quest);
            }
        }
        return result;
    }

    private static ItemStack iconOf(QuestDefinition quest) {
        Item item = GuiUtil.resolveItem(quest.icon());
        return new ItemStack(item != null ? item : Items.BOOK);
    }

    private void drawQuestList(GuiGraphics graphics, int mouseX, int mouseY) {
        this.questHits.clear();
        int qTop = this.contentY + 22; // выше — кнопки «Основные» / «Побочные»
        if (!ClientData.questsVisible()) {
            graphics.drawCenteredString(this.font, "Хаб квестов сейчас отключён администратором",
                    this.contentX + this.contentW / 2, qTop + this.contentH / 2 - 4, COLOR_DIM_TEXT);
            return;
        }
        // Администратору снизу нужно место под переключатель правила questqui.
        int viewH = this.contentH - 22 - (GuiUtil.isAdmin() ? 22 : 0);
        List<QuestDefinition> quests = sortedQuests();

        if (quests.isEmpty()) {
            this.questMax = 0;
            this.questScroll = 0;
            graphics.drawCenteredString(this.font, "Заданий пока нет",
                    this.contentX + this.contentW / 2, qTop + viewH / 2 - 4, COLOR_DIM_TEXT);
            return;
        }

        int lineHeight = this.font.lineHeight;
        int cardW = this.contentW - SCROLLBAR_WIDTH - 2;
        int textOffset = ACCENT_WIDTH + CARD_PADDING + ICON_COLUMN;
        int titleW = Math.max(20, cardW - textOffset - CARD_PADDING - STATUS_COLUMN_WIDTH);

        List<List<FormattedCharSequence>> titles = new ArrayList<>(quests.size());
        int[] heights = new int[quests.size()];
        int total = 0;
        for (int index = 0; index < quests.size(); index++) {
            QuestDefinition quest = quests.get(index);
            String title = quest.title().isBlank() ? quest.id() : quest.title();
            List<FormattedCharSequence> lines = wrap(title, titleW);
            titles.add(lines);
            heights[index] = Math.max(26,
                    CARD_PADDING * 2 + Math.max(1, lines.size()) * lineHeight + LINE_GAP + lineHeight);
            total += heights[index] + CARD_GAP;
        }
        total -= CARD_GAP;

        this.questMax = Math.max(0, total - viewH);
        this.questScroll = Mth.clamp(this.questScroll, 0.0, this.questMax);

        graphics.enableScissor(this.contentX, qTop, this.contentX + this.contentW, qTop + viewH);
        int y = qTop - (int) this.questScroll;
        for (int index = 0; index < quests.size(); index++) {
            QuestDefinition quest = quests.get(index);
            ClientData.Status status = ClientData.status(quest.id());
            int height = heights[index];
            int top = Math.max(y, qTop);
            int bottom = Math.min(y + height, qTop + viewH);
            boolean visible = bottom > top;
            boolean hovered = visible && mouseX >= this.contentX && mouseX < this.contentX + cardW
                    && mouseY >= top && mouseY < bottom;
            if (visible) {
                this.questHits.add(new QuestHit(quest.id(), this.contentX, top, this.contentX + cardW, bottom));
            }

            if (GuiAssets.draw(graphics, GuiAssets.Element.QUEST_CARD, this.contentX, y, cardW, height)) {
                if (hovered) {
                    graphics.fill(this.contentX, y, this.contentX + cardW, y + height, 0x22FFFFFF);
                }
            } else {
                int background = status == ClientData.Status.COMPLETED ? COLOR_CARD_DONE
                        : hovered ? COLOR_CARD_HOVER : COLOR_CARD;
                graphics.fill(this.contentX, y, this.contentX + cardW, y + height, background);
            }
            graphics.fill(this.contentX, y, this.contentX + ACCENT_WIDTH, y + height, statusColor(status));

            graphics.renderItem(iconOf(quest), this.contentX + ACCENT_WIDTH + CARD_PADDING, y + (height - 16) / 2);

            int textX = this.contentX + textOffset;
            int textY = y + CARD_PADDING;
            for (FormattedCharSequence line : titles.get(index)) {
                graphics.drawString(this.font, line, textX, textY,
                        status == ClientData.Status.COMPLETED ? COLOR_GRAY : COLOR_TEXT, true);
                textY += lineHeight;
            }

            String statusText = statusLabel(status);
            graphics.drawString(this.font, statusText,
                    this.contentX + cardW - CARD_PADDING - this.font.width(statusText),
                    y + CARD_PADDING, statusColor(status), true);

            int rewardY = y + height - CARD_PADDING - lineHeight;
            String rewardText = "Награда: " + quest.reward();
            graphics.drawString(this.font, rewardText, textX, rewardY, COLOR_GOLD, true);
            GuiUtil.drawCurrencyIcon(graphics, textX + this.font.width(rewardText) + 4, rewardY, 8);

            y += height + CARD_GAP;
        }
        graphics.disableScissor();

        if (this.questMax > 0) {
            int barLeft = this.contentX + this.contentW - SCROLLBAR_WIDTH;
            int thumbHeight = Math.max(16, viewH * viewH / total);
            int thumbTop = qTop + (int) ((viewH - thumbHeight) * (this.questScroll / this.questMax));
            graphics.fill(barLeft, qTop, barLeft + SCROLLBAR_WIDTH, qTop + viewH, 0x40FFFFFF);
            graphics.fill(barLeft, thumbTop, barLeft + SCROLLBAR_WIDTH, thumbTop + thumbHeight, 0xFFAAAAAA);
        }
    }

    private static int statusColor(ClientData.Status status) {
        return switch (status) {
            case ACTIVE -> COLOR_ACTIVE;
            case COMPLETED -> COLOR_GREEN;
            case AVAILABLE -> COLOR_AVAILABLE;
        };
    }

    private static String statusLabel(ClientData.Status status) {
        return switch (status) {
            case ACTIVE -> "Активно";
            case COMPLETED -> "Выполнено";
            case AVAILABLE -> "Доступно";
        };
    }

    // ------------------------------------------------------------------ окно задания

    private void drawQuestPopup(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        QuestDefinition quest = ClientData.definition(this.popupQuestId);
        if (quest == null) {
            return;
        }

        // Текст и заливка рисуются разными слоями, поэтому окно поднимаем по оси Z.
        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, POPUP_Z);

        graphics.fill(this.windowX, this.windowY, this.windowX + this.windowW, this.windowY + this.windowH, 0x99000000);
        graphics.fill(this.popupX - 1, this.popupY - 1, this.popupX + this.popupW + 1, this.popupY + this.popupH + 1,
                COLOR_POPUP_BORDER);
        if (!GuiAssets.draw(graphics, GuiAssets.Element.POPUP, this.popupX, this.popupY, this.popupW, this.popupH)) {
            graphics.fill(this.popupX, this.popupY, this.popupX + this.popupW, this.popupY + this.popupH,
                    QuestHudConfig.popupBackgroundColor());
        }

        int left = this.popupX + 10;
        int top = this.popupY + 8;
        int right = this.popupX + this.popupW - 10;
        int bottom = this.popupY + this.popupH - (GuiUtil.isAdmin() ? 52 : 34);
        int width = right - left - SCROLLBAR_WIDTH - 2;

        int contentHeight = layoutQuestPopup(null, quest, left, top, width);
        int viewHeight = bottom - top;
        this.popupMax = Math.max(0, contentHeight - viewHeight);
        this.popupScroll = Mth.clamp(this.popupScroll, 0.0, this.popupMax);

        graphics.enableScissor(left, top, right, bottom);
        layoutQuestPopup(graphics, quest, left, top - (int) this.popupScroll, width);
        graphics.disableScissor();

        if (this.popupMax > 0) {
            int barLeft = right - SCROLLBAR_WIDTH;
            int thumbHeight = Math.max(16, viewHeight * viewHeight / contentHeight);
            int thumbTop = top + (int) ((viewHeight - thumbHeight) * (this.popupScroll / this.popupMax));
            graphics.fill(barLeft, top, right, bottom, 0x40FFFFFF);
            graphics.fill(barLeft, thumbTop, right, thumbTop + thumbHeight, 0xFFAAAAAA);
        }

        this.popupAction.render(graphics, mouseX, mouseY, partialTick);
        this.popupClose.render(graphics, mouseX, mouseY, partialTick);
        this.popupDelete.render(graphics, mouseX, mouseY, partialTick);

        graphics.pose().popPose();
    }

    /** Раскладывает содержимое окна задания; при {@code graphics == null} только считает высоту. */
    private int layoutQuestPopup(GuiGraphics graphics, QuestDefinition quest, int x, int y, int width) {
        int lineHeight = this.font.lineHeight;
        int cursor = y;

        // Иконка слева, заголовок справа от неё.
        String title = quest.title().isBlank() ? quest.id() : quest.title();
        List<FormattedCharSequence> titleLines = wrap(title, width - 22);
        if (graphics != null) {
            graphics.renderItem(iconOf(quest), x, cursor);
            int titleY = cursor + Math.max(0, (16 - titleLines.size() * lineHeight) / 2);
            for (FormattedCharSequence line : titleLines) {
                graphics.drawString(this.font, line, x + 22, titleY, COLOR_TEXT, true);
                titleY += lineHeight;
            }
        }
        cursor += Math.max(16, titleLines.size() * lineHeight) + 4;

        List<FormattedCharSequence> description = wrap(quest.description(), width);
        for (FormattedCharSequence line : description) {
            if (graphics != null) {
                graphics.drawString(this.font, line, x, cursor, COLOR_GRAY, true);
            }
            cursor += lineHeight;
        }
        if (!description.isEmpty()) {
            cursor += 4;
        }

        ClientData.Status status = ClientData.status(quest.id());
        int[] progress = ClientData.progress(quest.id());

        if (!quest.requirements().isEmpty()) {
            if (graphics != null) {
                graphics.drawString(this.font, "Требуется:", x, cursor, COLOR_ACTIVE, true);
            }
            cursor += lineHeight + 2;

            List<QuestRequirement> requirements = quest.requirements();
            for (int index = 0; index < requirements.size(); index++) {
                if (graphics != null) {
                    drawRequirement(graphics, requirements.get(index), status, progress, index, x, cursor, width);
                }
                cursor += 18;
            }
            cursor += 2;
        }

        if (graphics != null) {
            String rewardText = "Награда: " + quest.reward();
            graphics.drawString(this.font, rewardText, x, cursor + 1, COLOR_GOLD, true);
            GuiUtil.drawCurrencyIcon(graphics, x + this.font.width(rewardText) + 4, cursor + 1, 8);
        }
        cursor += lineHeight + 2;

        return cursor - y;
    }

    private void drawRequirement(GuiGraphics graphics, QuestRequirement requirement, ClientData.Status status,
                                 int[] progress, int index, int x, int y, int width) {
        Item item = GuiUtil.resolveItem(requirement.item());
        String name;
        if (item != null) {
            graphics.renderItem(new ItemStack(item), x, y);
            name = item.getDescription().getString();
        } else {
            name = requirement.item();
        }

        String countText;
        int countColor = COLOR_TEXT;
        if (status == ClientData.Status.COMPLETED) {
            countText = requirement.count() + "/" + requirement.count();
            countColor = COLOR_GREEN;
        } else if (status == ClientData.Status.ACTIVE) {
            int done = progress != null && index < progress.length ? progress[index] : 0;
            countText = done + "/" + requirement.count();
            countColor = done >= requirement.count() ? COLOR_GREEN : COLOR_TEXT;
        } else {
            countText = "x" + requirement.count();
        }

        int countWidth = this.font.width(countText);
        int nameWidth = Math.max(10, width - 20 - countWidth - 6);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(name, nameWidth), x + 20, y + 4, COLOR_TEXT, true);
        graphics.drawString(this.font, countText, x + width - countWidth, y + 4, countColor, true);
    }

    // =====================================================================================
    // Вспомогательное
    // =====================================================================================

    private List<FormattedCharSequence> wrap(String rawText, int width) {
        if (rawText == null || rawText.isBlank()) {
            return List.of();
        }
        return this.font.split(QuestHudText.parse(rawText), width);
    }

    // =====================================================================================
    // Ввод
    // =====================================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Кнопки и ползунок (скрытые и неактивные сами игнорируют клик).
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (this.questPopup) {
            boolean inside = mouseX >= this.popupX && mouseX < this.popupX + this.popupW
                    && mouseY >= this.popupY && mouseY < this.popupY + this.popupH;
            if (!inside) {
                this.questPopup = false;
            }
            return true;
        }

        if (this.tab == Tab.PUBLICATIONS) {
            return this.publications.mouseClicked(mouseX, mouseY, button);
        }
        if (this.tab == Tab.LEADERS) {
            return this.leaders.mouseClicked(mouseX, mouseY, button);
        }
        if (this.tab == Tab.UPGRADES) {
            return this.upgrades.mouseClicked(mouseX, mouseY, button);
        }
        if (button != 0) {
            return false;
        }
        if (this.tab == Tab.QUESTS) {
            for (QuestHit hit : this.questHits) {
                if (mouseX >= hit.x1() && mouseX < hit.x2() && mouseY >= hit.y1() && mouseY < hit.y2()) {
                    this.popupQuestId = hit.id();
                    this.popupScroll = 0;
                    this.questPopup = true;
                    return true;
                }
            }
        } else if (this.tab == Tab.SHOP) {
            for (ShopHit hit : this.shopHits) {
                if (mouseX >= hit.x1() && mouseX < hit.x2() && mouseY >= hit.y1() && mouseY < hit.y2()) {
                    this.selectedListingId = hit.id();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.questPopup) {
            this.popupScroll = Mth.clamp(this.popupScroll - delta * SCROLL_STEP, 0.0, this.popupMax);
        } else if (this.tab == Tab.QUESTS) {
            this.questScroll = Mth.clamp(this.questScroll - delta * SCROLL_STEP, 0.0, this.questMax);
        } else if (this.tab == Tab.PUBLICATIONS) {
            this.publications.mouseScrolled(delta);
        } else if (this.tab == Tab.LEADERS) {
            this.leaders.mouseScrolled(delta);
        } else if (this.tab != Tab.SHOP) {
            return true;
        } else if (mouseX < this.contentX + this.gridW) {
            this.shopScroll = Mth.clamp(this.shopScroll - delta * SCROLL_STEP, 0.0, this.shopMax);
        } else if (selectedListing() != null && mouseY >= this.descTop && mouseY < this.descBottom) {
            this.descScroll = Mth.clamp(this.descScroll - delta * SCROLL_STEP, 0.0, this.descMax);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && this.questPopup) {
            this.questPopup = false;
            return true;
        }
        if (QuestKeys.OPEN_MENU.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
