package com.unitsnnt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.UUID;

/**
 * Мелкие общие функции для экранов мода.
 */
public final class GuiUtil {

    private static final int COLOR_CURRENCY_SQUARE = 0xFFE6C84A;

    private GuiUtil() {
    }

    /** Предмет по id; {@code null}, если id пуст, неверен или предмета нет. */
    public static Item resolveItem(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        ResourceLocation location = ResourceLocation.tryParse(id.trim());
        if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
            return null;
        }
        Item item = ForgeRegistries.ITEMS.getValue(location);
        return item == Items.AIR ? null : item;
    }

    /** Ширина правой колонки экрана, в которой всегда стоит модель игрока. */
    public static final int MODEL_COLUMN = 60;

    /** Левый край окна: при достаточной ширине экрана окно сдвинуто влево, чтобы не закрывать модель игрока. */
    public static int windowLeft(int screenWidth, int windowWidth) {
        return Math.max(8, (screenWidth - windowWidth - MODEL_COLUMN) / 2);
    }

    /** Модель игрока (поворачивается за курсором). {@code feetY} — уровень ног, {@code x} — центр по горизонтали. */
    public static void drawPlayerModel(GuiGraphics graphics, int x, int feetY, int scale, int mouseX, int mouseY) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, x, feetY, scale,
                (float) (x - mouseX), (float) (feetY - scale * 5 / 3.0f - mouseY), player);
    }

    /** OP (уровень 2) или креатив: для этих игроков доступны админские действия (сервер проверяет заново). */
    public static boolean isAdmin() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && (minecraft.player.isCreative() || minecraft.player.hasPermissions(2));
    }

    public static boolean isCreative() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null && minecraft.player.isCreative();
    }

    public static UUID selfId() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? new UUID(0L, 0L) : minecraft.player.getUUID();
    }

    /** Голова игрока: скин онлайн-игрока или стандартный (для офлайн). */
    public static void drawHead(GuiGraphics graphics, UUID id, int x, int y, int size) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        PlayerInfo info = connection == null ? null : connection.getPlayerInfo(id);
        ResourceLocation skin = info != null ? info.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin(id);
        PlayerFaceRenderer.draw(graphics, skin, x, y, size);
    }

    /** Короткая запись числа для тесных мест: 12500 -> 12K. */
    public static String compact(long value) {
        if (value < 10_000L) {
            return Long.toString(value);
        }
        if (value < 1_000_000L) {
            return (value / 1_000L) + "K";
        }
        if (value < 1_000_000_000L) {
            return (value / 1_000_000L) + "M";
        }
        return (value / 1_000_000_000L) + "B";
    }

    /** Иконка валюты: PNG из папки интерфейса либо простой квадрат. */
    public static void drawCurrencyIcon(GuiGraphics graphics, int x, int y, int size) {
        if (GuiAssets.draw(graphics, GuiAssets.Element.CURRENCY, x, y, size, size)) {
            return;
        }
        graphics.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000);
        graphics.fill(x, y, x + size, y + size, COLOR_CURRENCY_SQUARE);
    }
}
