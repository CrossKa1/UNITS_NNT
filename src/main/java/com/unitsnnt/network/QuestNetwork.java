package com.unitsnnt.network;

import com.unitsnnt.UnitsNntMod;
import com.unitsnnt.client.ClientPacketHandler;
import com.unitsnnt.server.ChipService;
import com.unitsnnt.server.LeaderService;
import com.unitsnnt.server.PublicationService;
import com.unitsnnt.server.QuestService;
import com.unitsnnt.server.ShopService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Сетевой канал мода (Forge SimpleChannel).
 *
 * <p>Сервер -> клиент: определения заданий, ассортимент, данные игрока, результат, открыть меню,
 * лидеры и профили, публикации и их детали, всплывающие уведомления. Клиент -> сервер: все действия
 * игрока. Серверные обработчики сами проверяют права и ограничивают частоту запросов.</p>
 */
public final class QuestNetwork {

    private static final String PROTOCOL_VERSION = "6";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(UnitsNntMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextMessageId = 0;

    private QuestNetwork() {
    }

    // ---------------------------------------------------------------- регистрация

    public static void register() {
        // --- сервер -> клиент ---
        s2c(DefinitionsPacket.class, DefinitionsPacket::encode, DefinitionsPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleDefinitions(p)));
        s2c(PlayerDataPacket.class, PlayerDataPacket::encode, PlayerDataPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handlePlayerData(p)));
        s2c(ResultPacket.class, ResultPacket::encode, ResultPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleResult(p)));
        s2c(OpenMenuPacket.class, OpenMenuPacket::encode, OpenMenuPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleOpenMenu()));
        s2c(ShopListPacket.class, ShopListPacket::encode, ShopListPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleShop(p)));
        s2c(Packets.LeadersPacket.class, Packets.LeadersPacket::encode, Packets.LeadersPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleLeaders(p)));
        s2c(Packets.ProfilePacket.class, Packets.ProfilePacket::encode, Packets.ProfilePacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleProfile(p)));
        s2c(Packets.PublicationsPacket.class, Packets.PublicationsPacket::encode, Packets.PublicationsPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handlePublications(p)));
        s2c(Packets.PublicationDetailPacket.class, Packets.PublicationDetailPacket::encode,
                Packets.PublicationDetailPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleDetail(p)));
        s2c(Packets.ToastPacket.class, Packets.ToastPacket::encode, Packets.ToastPacket::decode,
                p -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandler.handleToast(p)));

        // --- клиент -> сервер (действия; с ограничением частоты) ---
        c2s(AcceptQuestPacket.class, AcceptQuestPacket::encode, AcceptQuestPacket::decode,
                (p, player) -> QuestService.accept(player, p.questId()), true);
        c2s(CollectQuestPacket.class, CollectQuestPacket::encode, CollectQuestPacket::decode,
                (p, player) -> QuestService.collect(player, p.questId()), true);
        c2s(TransferPacket.class, TransferPacket::encode, TransferPacket::decode,
                (p, player) -> QuestService.transfer(player, p.targetName(), p.amount()), true);
        c2s(BuyPacket.class, BuyPacket::encode, BuyPacket::decode,
                (p, player) -> ShopService.buy(player, p.listingId(), p.quantity()), true);
        c2s(PublishShopItemPacket.class, PublishShopItemPacket::encode, PublishShopItemPacket::decode,
                (p, player) -> ShopService.publish(player, p.stack(), p.price(), p.description()), true);
        c2s(CreateQuestPacket.class, CreateQuestPacket::encode, CreateQuestPacket::decode,
                (p, player) -> ShopService.createQuest(player, p), true);
        c2s(Packets.ProfileEditPacket.class, Packets.ProfileEditPacket::encode, Packets.ProfileEditPacket::decode,
                LeaderService::edit, true);
        c2s(Packets.LeaderAdminPacket.class, Packets.LeaderAdminPacket::encode, Packets.LeaderAdminPacket::decode,
                LeaderService::admin, true);
        c2s(Packets.SettingPacket.class, Packets.SettingPacket::encode, Packets.SettingPacket::decode,
                LeaderService::setting, true);
        c2s(Packets.CreatePublicationPacket.class, Packets.CreatePublicationPacket::encode,
                Packets.CreatePublicationPacket::decode, PublicationService::create, true);
        c2s(Packets.VotePacket.class, Packets.VotePacket::encode, Packets.VotePacket::decode,
                PublicationService::vote, true);
        c2s(Packets.CommentPacket.class, Packets.CommentPacket::encode, Packets.CommentPacket::decode,
                PublicationService::comment, true);
        c2s(Packets.DeletePublicationPacket.class, Packets.DeletePublicationPacket::encode,
                Packets.DeletePublicationPacket::decode, PublicationService::delete, true);
        c2s(Packets.DeleteQuestPacket.class, Packets.DeleteQuestPacket::encode, Packets.DeleteQuestPacket::decode,
                QuestService::deleteQuest, true);
        c2s(Packets.ChipPacket.class, Packets.ChipPacket::encode, Packets.ChipPacket::decode,
                ChipService::handle, true);
        c2s(Packets.QuestRulePacket.class, Packets.QuestRulePacket::encode, Packets.QuestRulePacket::decode,
                QuestService::setQuestRule, true);

        // --- запросы на чтение (дёшево, без общего ограничения) ---
        c2s(Packets.ProfileRequestPacket.class, Packets.ProfileRequestPacket::encode,
                Packets.ProfileRequestPacket::decode, LeaderService::sendProfile, false);
        c2s(Packets.DetailRequestPacket.class, Packets.DetailRequestPacket::encode,
                Packets.DetailRequestPacket::decode, PublicationService::sendDetail, false);
    }

    private static <T> void s2c(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                Function<FriendlyByteBuf, T> decoder, Consumer<T> handler) {
        CHANNEL.messageBuilder(type, nextMessageId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(encoder)
                .decoder(decoder)
                .consumerMainThread((message, context) -> handler.accept(message))
                .add();
    }

    private static <T> void c2s(Class<T> type, BiConsumer<T, FriendlyByteBuf> encoder,
                                Function<FriendlyByteBuf, T> decoder, BiConsumer<T, ServerPlayer> handler,
                                boolean limited) {
        CHANNEL.messageBuilder(type, nextMessageId++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(encoder)
                .decoder(decoder)
                .consumerMainThread((message, context) -> {
                    ServerPlayer sender = context.get().getSender();
                    if (sender == null || (limited && !QuestService.allowAction(sender))) {
                        return;
                    }
                    if (limited && QuestService.hubBlocked(sender)) {
                        QuestService.fail(sender, "Профиль деактивирован: хаб недоступен.");
                        return;
                    }
                    handler.accept(message, sender);
                })
                .add();
    }

    // ---------------------------------------------------------------- отправка

    /**
     * Отправляет пакет игроку. Если у клиента нет канала (мод не установлен),
     * это не должно ломать работу сервера.
     */
    public static void sendTo(ServerPlayer player, Object packet) {
        if (player == null || player.connection == null) {
            return;
        }
        if (!player.connection.isAcceptingMessages()) {
            return;
        }
        try {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        } catch (Exception exception) {
            UnitsNntMod.LOGGER.warn("Не удалось отправить пакет игроку {}: {}",
                    player.getGameProfile().getName(), exception.getMessage());
        }
    }
}
