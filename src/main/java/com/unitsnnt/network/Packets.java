package com.unitsnnt.network;

import com.unitsnnt.leaders.LeaderEntry;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Пакеты лидеров, профилей, публикаций, настроек и правила квестов.
 * Сервер -> клиент: {@link LeadersPacket}, {@link ProfilePacket}, {@link PublicationsPacket},
 * {@link PublicationDetailPacket}, {@link ToastPacket}. Остальные идут от клиента к серверу.
 */
public final class Packets {

    public static final int MAX_ENTRIES = 300;
    public static final int MAX_SUMMARIES = 200;
    public static final int MAX_COMMENTS = 100;

    private Packets() {
    }

    // ---------------------------------------------------------------- общие куски

    private static String cut(String value, int max) {
        String text = value == null ? "" : value;
        return text.length() <= max ? text : text.substring(0, max);
    }

    static void writeEntry(FriendlyByteBuf buffer, LeaderEntry entry) {
        buffer.writeUUID(entry.id());
        buffer.writeUtf(cut(entry.name(), 32), 32);
        buffer.writeVarInt(entry.rank());
        buffer.writeVarLong(entry.balance() + 1L); // -1 (скрыто) кодируем как 0
        buffer.writeBoolean(entry.online());
        buffer.writeVarInt(entry.status());
        buffer.writeVarInt(entry.deaths());
        buffer.writeVarInt(entry.quests());
        buffer.writeVarInt(entry.reputation());
        buffer.writeUtf(cut(entry.naiv(), LeaderEntry.MAX_NAIV), LeaderEntry.MAX_NAIV);
        buffer.writeVarInt(entry.job());
    }

    static LeaderEntry readEntry(FriendlyByteBuf buffer) {
        return new LeaderEntry(buffer.readUUID(), buffer.readUtf(32), buffer.readVarInt(),
                buffer.readVarLong() - 1L, buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readUtf(LeaderEntry.MAX_NAIV), buffer.readVarInt());
    }

    // ---------------------------------------------------------------- сервер -> клиент

    /** Лидерборд для конкретного зрителя (скрытая валюта других игроков заменена на -1). */
    public record LeadersPacket(List<LeaderEntry> entries) {
        public void encode(FriendlyByteBuf buffer) {
            int size = Math.min(this.entries.size(), MAX_ENTRIES);
            buffer.writeVarInt(size);
            for (int index = 0; index < size; index++) {
                writeEntry(buffer, this.entries.get(index));
            }
        }

        public static LeadersPacket decode(FriendlyByteBuf buffer) {
            int size = Math.min(buffer.readVarInt(), MAX_ENTRIES);
            List<LeaderEntry> entries = new ArrayList<>(size);
            for (int index = 0; index < size; index++) {
                entries.add(readEntry(buffer));
            }
            return new LeadersPacket(entries);
        }
    }

    /** Профиль одного игрока (в том числе скрытого или отсутствующего в списке). */
    public record ProfilePacket(LeaderEntry entry) {
        public void encode(FriendlyByteBuf buffer) {
            writeEntry(buffer, this.entry);
        }

        public static ProfilePacket decode(FriendlyByteBuf buffer) {
            return new ProfilePacket(readEntry(buffer));
        }
    }

    /** Краткая запись публикации для списка; myVote: 1 — лайк, -1 — дизлайк, 0 — нет. */
    public record Summary(long id, int type, UUID authorId, String authorName, String icon, String title,
                          int likes, int dislikes, int comments, int myVote, long createdAt) {
    }

    public record PublicationsPacket(List<Summary> items) {
        public void encode(FriendlyByteBuf buffer) {
            int size = Math.min(this.items.size(), MAX_SUMMARIES * 2);
            buffer.writeVarInt(size);
            for (int index = 0; index < size; index++) {
                Summary s = this.items.get(index);
                buffer.writeVarLong(s.id());
                buffer.writeVarInt(s.type());
                buffer.writeUUID(s.authorId());
                buffer.writeUtf(cut(s.authorName(), 32), 32);
                buffer.writeUtf(cut(s.icon(), 100), 100);
                buffer.writeUtf(cut(s.title(), 60), 60);
                buffer.writeVarInt(s.likes());
                buffer.writeVarInt(s.dislikes());
                buffer.writeVarInt(s.comments());
                buffer.writeVarInt(s.myVote() + 1);
                buffer.writeVarLong(s.createdAt());
            }
        }

        public static PublicationsPacket decode(FriendlyByteBuf buffer) {
            int size = Math.min(buffer.readVarInt(), MAX_SUMMARIES * 2);
            List<Summary> items = new ArrayList<>(size);
            for (int index = 0; index < size; index++) {
                items.add(new Summary(buffer.readVarLong(), buffer.readVarInt(), buffer.readUUID(),
                        buffer.readUtf(32), buffer.readUtf(100), buffer.readUtf(60), buffer.readVarInt(),
                        buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt() - 1, buffer.readVarLong()));
            }
            return new PublicationsPacket(items);
        }
    }

    public record CommentView(UUID authorId, String authorName, String text, long time) {
    }

    /** Полный текст публикации и комментарии (запрашивается при открытии). */
    public record PublicationDetailPacket(long id, String text, List<CommentView> comments) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarLong(this.id);
            buffer.writeUtf(cut(this.text, 2000), 2000);
            int size = Math.min(this.comments.size(), MAX_COMMENTS);
            buffer.writeVarInt(size);
            for (int index = 0; index < size; index++) {
                CommentView c = this.comments.get(index);
                buffer.writeUUID(c.authorId());
                buffer.writeUtf(cut(c.authorName(), 32), 32);
                buffer.writeUtf(cut(c.text(), 1000), 1000);
                buffer.writeVarLong(c.time());
            }
        }

        public static PublicationDetailPacket decode(FriendlyByteBuf buffer) {
            long id = buffer.readVarLong();
            String text = buffer.readUtf(2000);
            int size = Math.min(buffer.readVarInt(), MAX_COMMENTS);
            List<CommentView> comments = new ArrayList<>(size);
            for (int index = 0; index < size; index++) {
                comments.add(new CommentView(buffer.readUUID(), buffer.readUtf(32), buffer.readUtf(1000),
                        buffer.readVarLong()));
            }
            return new PublicationDetailPacket(id, text, comments);
        }
    }

    /** Всплывающее оповещение о новом уведомлении. */
    public record ToastPacket(String icon, String title, String text) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUtf(cut(this.icon, 100), 100);
            buffer.writeUtf(cut(this.title, 60), 60);
            buffer.writeUtf(cut(this.text, 200), 200);
        }

        public static ToastPacket decode(FriendlyByteBuf buffer) {
            return new ToastPacket(buffer.readUtf(100), buffer.readUtf(60), buffer.readUtf(200));
        }
    }

    // ---------------------------------------------------------------- клиент -> сервер

    public record ProfileRequestPacket(UUID id) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(this.id);
        }

        public static ProfileRequestPacket decode(FriendlyByteBuf buffer) {
            return new ProfileRequestPacket(buffer.readUUID());
        }
    }

    /** Правка профиля (OP или креатив). field: 0 — репутация, 1 — НАИВ, 2 — должность. */
    public record ProfileEditPacket(UUID id, int field, String value) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUUID(this.id);
            buffer.writeVarInt(this.field);
            buffer.writeUtf(cut(this.value, 64), 64);
        }

        public static ProfileEditPacket decode(FriendlyByteBuf buffer) {
            return new ProfileEditPacket(buffer.readUUID(), buffer.readVarInt(), buffer.readUtf(64));
        }
    }

    /** «Настроить лидеры»: 0 создать, 1 удалить, 2 деактивировать, 3 активировать, 4 скрыть, 5 показать. */
    public record LeaderAdminPacket(String name, int action) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUtf(cut(this.name, 32), 32);
            buffer.writeVarInt(this.action);
        }

        public static LeaderAdminPacket decode(FriendlyByteBuf buffer) {
            return new LeaderAdminPacket(buffer.readUtf(32), buffer.readVarInt());
        }
    }

    /** Настройка игрока: 0 — валюта скрыта, 1 — уведомления скрыты. */
    public record SettingPacket(int which, boolean value) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(this.which);
            buffer.writeBoolean(this.value);
        }

        public static SettingPacket decode(FriendlyByteBuf buffer) {
            return new SettingPacket(buffer.readVarInt(), buffer.readBoolean());
        }
    }

    public record CreatePublicationPacket(int type, String icon, String title, String text) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(this.type);
            buffer.writeUtf(cut(this.icon, 100), 100);
            buffer.writeUtf(cut(this.title, 60), 60);
            buffer.writeUtf(cut(this.text, 2000), 2000);
        }

        public static CreatePublicationPacket decode(FriendlyByteBuf buffer) {
            return new CreatePublicationPacket(buffer.readVarInt(), buffer.readUtf(100), buffer.readUtf(60),
                    buffer.readUtf(2000));
        }
    }

    public record VotePacket(long id, boolean like) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarLong(this.id);
            buffer.writeBoolean(this.like);
        }

        public static VotePacket decode(FriendlyByteBuf buffer) {
            return new VotePacket(buffer.readVarLong(), buffer.readBoolean());
        }
    }

    public record CommentPacket(long id, String text) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarLong(this.id);
            buffer.writeUtf(cut(this.text, 1000), 1000);
        }

        public static CommentPacket decode(FriendlyByteBuf buffer) {
            return new CommentPacket(buffer.readVarLong(), buffer.readUtf(1000));
        }
    }

    public record DeletePublicationPacket(long id) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarLong(this.id);
        }

        public static DeletePublicationPacket decode(FriendlyByteBuf buffer) {
            return new DeletePublicationPacket(buffer.readVarLong());
        }
    }

    public record DetailRequestPacket(long id) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarLong(this.id);
        }

        public static DetailRequestPacket decode(FriendlyByteBuf buffer) {
            return new DetailRequestPacket(buffer.readVarLong());
        }
    }

    /** Удаление квеста (OP или креатив). */
    public record DeleteQuestPacket(String id) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeUtf(cut(this.id, 32), 32);
        }

        public static DeleteQuestPacket decode(FriendlyByteBuf buffer) {
            return new DeleteQuestPacket(buffer.readUtf(32));
        }
    }

    /** Чип в слот («Улучшения»): equip — вставить чип из инвентаря, иначе вынуть. */
    public record ChipPacket(int slot, boolean equip) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeVarInt(this.slot);
            buffer.writeBoolean(this.equip);
        }

        public static ChipPacket decode(FriendlyByteBuf buffer) {
            return new ChipPacket(buffer.readVarInt(), buffer.readBoolean());
        }
    }

    /** Переключатель правила questqui из админ-панели (OP или креатив). */
    public record QuestRulePacket(boolean enabled) {
        public void encode(FriendlyByteBuf buffer) {
            buffer.writeBoolean(this.enabled);
        }

        public static QuestRulePacket decode(FriendlyByteBuf buffer) {
            return new QuestRulePacket(buffer.readBoolean());
        }
    }
}
