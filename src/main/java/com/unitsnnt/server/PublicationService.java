package com.unitsnnt.server;

import com.unitsnnt.network.Packets;
import com.unitsnnt.network.QuestNetwork;
import com.unitsnnt.social.Publication;
import com.unitsnnt.social.PublicationData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * «Газета» и «Уведомления»: создание, лайки и дизлайки, комментарии, удаление.
 * Все права проверяются здесь. Список (краткие записи) рассылается при изменениях,
 * полный текст и комментарии отправляются только тому, кто открыл публикацию.
 */
public final class PublicationService {

    private PublicationService() {
    }

    // ------------------------------------------------------------------ рассылка

    public static void sendSummaries(ServerPlayer player) {
        List<Packets.Summary> items = new ArrayList<>();
        List<Publication> all = PublicationData.get(player.server).items();
        UUID viewer = player.getUUID();
        for (int index = all.size() - 1; index >= 0; index--) { // новые первыми
            Publication item = all.get(index);
            int myVote = item.likes.contains(viewer) ? 1 : item.dislikes.contains(viewer) ? -1 : 0;
            items.add(new Packets.Summary(item.id, item.type, item.authorId, item.authorName, item.icon,
                    item.title, item.likes.size(), item.dislikes.size(), item.comments.size(), myVote,
                    item.createdAt));
        }
        QuestNetwork.sendTo(player, new Packets.PublicationsPacket(items));
    }

    private static void broadcastSummaries(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendSummaries(player);
        }
    }

    public static void sendDetail(Packets.DetailRequestPacket packet, ServerPlayer player) {
        Publication item = PublicationData.get(player.server).find(packet.id());
        if (item != null) {
            sendDetailTo(player, item);
        }
    }

    private static void sendDetailTo(ServerPlayer player, Publication item) {
        List<Packets.CommentView> comments = new ArrayList<>();
        for (Publication.Comment comment : item.comments) {
            comments.add(new Packets.CommentView(comment.authorId(), comment.authorName(), comment.text(), comment.time()));
        }
        QuestNetwork.sendTo(player, new Packets.PublicationDetailPacket(item.id, item.text, comments));
    }

    // ------------------------------------------------------------------ действия

    public static void create(Packets.CreatePublicationPacket packet, ServerPlayer player) {
        int type = packet.type() == Publication.TYPE_NOTICE ? Publication.TYPE_NOTICE : Publication.TYPE_NEWS;
        if (type == Publication.TYPE_NOTICE && !player.isCreative()) {
            QuestService.fail(player, "Уведомления могут создавать только игроки в творческом режиме.");
            return;
        }

        String title = clean(packet.title(), Publication.MAX_TITLE, false);
        String text = clean(packet.text(), Publication.MAX_TEXT, true);
        if (title.isEmpty()) {
            QuestService.fail(player, "Введите название.");
            return;
        }
        if (text.isEmpty()) {
            QuestService.fail(player, "Введите текст.");
            return;
        }

        String icon = packet.icon() == null ? "" : packet.icon().trim();
        if (!icon.isEmpty()) {
            ResourceLocation location = ResourceLocation.tryParse(icon);
            if (location == null || !ForgeRegistries.ITEMS.containsKey(location)) {
                QuestService.fail(player, "Неизвестный предмет для иконки.");
                return;
            }
            icon = location.toString();
        }

        PublicationData data = PublicationData.get(player.server);
        while (data.count(type) >= Publication.MAX_PER_TYPE) {
            data.removeOldest(type);
        }
        Publication item = new Publication(data.allocateId(), type, player.getUUID(),
                player.getGameProfile().getName(), icon, title, text, System.currentTimeMillis());
        data.items().add(item);
        data.setDirty();

        broadcastSummaries(player.server);
        QuestService.ok(player, type == Publication.TYPE_NOTICE ? "Уведомление опубликовано." : "Публикация создана.");

        if (type == Publication.TYPE_NOTICE) {
            String preview = text.length() <= 120 ? text : text.substring(0, 120);
            for (ServerPlayer target : player.server.getPlayerList().getPlayers()) {
                if (!QuestService.data(target).notificationsHidden) {
                    QuestNetwork.sendTo(target, new Packets.ToastPacket(icon, title, preview));
                }
            }
        }
    }

    /** Лайк/дизлайк: повторное нажатие снимает голос, противоположный голос заменяется. */
    public static void vote(Packets.VotePacket packet, ServerPlayer player) {
        PublicationData data = PublicationData.get(player.server);
        Publication item = data.find(packet.id());
        if (item == null) {
            QuestService.fail(player, "Публикация не найдена.");
            return;
        }
        UUID id = player.getUUID();
        if (packet.like()) {
            if (!item.likes.remove(id)) {
                item.likes.add(id);
                item.dislikes.remove(id);
            }
        } else {
            if (item.type == Publication.TYPE_NOTICE) {
                QuestService.fail(player, "У уведомлений нет дизлайков.");
                return;
            }
            if (!item.dislikes.remove(id)) {
                item.dislikes.add(id);
                item.likes.remove(id);
            }
        }
        data.setDirty();
        broadcastSummaries(player.server);
    }

    public static void comment(Packets.CommentPacket packet, ServerPlayer player) {
        PublicationData data = PublicationData.get(player.server);
        Publication item = data.find(packet.id());
        if (item == null) {
            QuestService.fail(player, "Публикация не найдена.");
            return;
        }
        String text = clean(packet.text(), Publication.MAX_COMMENT, true);
        if (text.isEmpty()) {
            QuestService.fail(player, "Введите текст комментария.");
            return;
        }
        if (item.comments.size() >= Publication.MAX_COMMENTS) {
            QuestService.fail(player, "Под этой публикацией уже максимум комментариев.");
            return;
        }
        item.comments.add(new Publication.Comment(player.getUUID(), player.getGameProfile().getName(), text,
                System.currentTimeMillis()));
        data.setDirty();
        broadcastSummaries(player.server);
        sendDetailTo(player, item);
    }

    public static void delete(Packets.DeletePublicationPacket packet, ServerPlayer player) {
        PublicationData data = PublicationData.get(player.server);
        Publication item = data.find(packet.id());
        if (item == null) {
            QuestService.fail(player, "Публикация не найдена.");
            return;
        }
        boolean allowed = QuestService.isAdmin(player)
                || (item.type == Publication.TYPE_NEWS && item.authorId.equals(player.getUUID()));
        if (!allowed) {
            QuestService.fail(player, "Удалить может только создатель, OP или игрок в креативе.");
            return;
        }
        data.items().remove(item);
        data.setDirty();
        broadcastSummaries(player.server);
        QuestService.ok(player, "Удалено.");
    }

    /** Убирает управляющие символы (переводы строк — по желанию), обрезает до лимита. */
    private static String clean(String value, int max, boolean keepNewlines) {
        if (value == null) {
            return "";
        }
        String text = keepNewlines
                ? value.replaceAll("[\\p{Cntrl}&&[^\n]]", " ")
                : value.replaceAll("\\p{Cntrl}", " ");
        text = text.trim();
        return text.length() <= max ? text : text.substring(0, max);
    }
}
