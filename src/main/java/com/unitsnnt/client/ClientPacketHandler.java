package com.unitsnnt.client;

import com.unitsnnt.network.DefinitionsPacket;
import com.unitsnnt.network.Packets;
import com.unitsnnt.network.PlayerDataPacket;
import com.unitsnnt.network.ResultPacket;
import com.unitsnnt.network.ShopListPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Обработчики пакетов на клиенте. Загружается только на стороне клиента.
 */
public final class ClientPacketHandler {

    private ClientPacketHandler() {
    }

    public static void handleDefinitions(DefinitionsPacket packet) {
        ClientData.applyDefinitions(packet.quests());
    }

    public static void handleShop(ShopListPacket packet) {
        ClientData.applyShop(packet.listings());
    }

    public static void handleLeaders(Packets.LeadersPacket packet) {
        ClientData.applyLeaders(packet.entries());
    }

    public static void handleProfile(Packets.ProfilePacket packet) {
        ClientData.applyProfile(packet.entry());
    }

    public static void handlePublications(Packets.PublicationsPacket packet) {
        ClientData.applyPublications(packet.items());
    }

    public static void handleDetail(Packets.PublicationDetailPacket packet) {
        ClientData.applyDetail(packet);
    }

    public static void handleToast(Packets.ToastPacket packet) {
        if (!ClientData.notificationsHidden()) {
            ToastOverlay.enqueue(packet.icon(), packet.title(), packet.text());
        }
    }

    public static void handlePlayerData(PlayerDataPacket packet) {
        ClientData.applyPlayerData(packet);
    }

    public static void handleResult(ResultPacket packet) {
        ClientData.showMessage(packet.message(), packet.success());

        // Если меню закрыто, показываем результат над хотбаром, иначе он виден в строке статуса меню.
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && !(minecraft.screen instanceof MainMenuScreen)) {
            minecraft.player.displayClientMessage(
                    Component.literal(packet.message())
                            .withStyle(packet.success() ? ChatFormatting.GREEN : ChatFormatting.RED),
                    true);
        }
    }

    public static void handleOpenMenu() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.setScreen(new StartScreen());
        }
    }
}
