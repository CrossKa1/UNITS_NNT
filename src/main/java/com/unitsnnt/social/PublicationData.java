package com.unitsnnt.social;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Хранилище публикаций и уведомлений в данных мира (пишется вместе с сохранением мира).
 */
public final class PublicationData extends SavedData {

    private static final String NAME = "units_nnt_publications";

    private final List<Publication> items = new ArrayList<>();
    private long nextId = 1L;

    public static PublicationData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(PublicationData::load, PublicationData::new, NAME);
    }

    public List<Publication> items() {
        return this.items;
    }

    public Publication find(long id) {
        for (Publication item : this.items) {
            if (item.id == id) {
                return item;
            }
        }
        return null;
    }

    public long allocateId() {
        return this.nextId++;
    }

    public int count(int type) {
        int count = 0;
        for (Publication item : this.items) {
            if (item.type == type) {
                count++;
            }
        }
        return count;
    }

    /** Удаляет самую старую публикацию данного типа. */
    public void removeOldest(int type) {
        for (int index = 0; index < this.items.size(); index++) {
            if (this.items.get(index).type == type) {
                this.items.remove(index);
                return;
            }
        }
    }

    public static PublicationData load(CompoundTag tag) {
        PublicationData data = new PublicationData();
        data.nextId = Math.max(1L, tag.getLong("NextId"));
        ListTag list = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag entry = list.getCompound(index);
            if (!entry.hasUUID("Author")) {
                continue;
            }
            Publication item = new Publication(entry.getLong("Id"), entry.getInt("Type"), entry.getUUID("Author"),
                    entry.getString("AuthorName"), entry.getString("Icon"), entry.getString("Title"),
                    entry.getString("Text"), entry.getLong("Created"));
            readIds(entry.getList("Likes", Tag.TAG_STRING), item.likes);
            readIds(entry.getList("Dislikes", Tag.TAG_STRING), item.dislikes);
            ListTag comments = entry.getList("Comments", Tag.TAG_COMPOUND);
            for (int c = 0; c < comments.size(); c++) {
                CompoundTag comment = comments.getCompound(c);
                if (comment.hasUUID("Author")) {
                    item.comments.add(new Publication.Comment(comment.getUUID("Author"),
                            comment.getString("AuthorName"), comment.getString("Text"), comment.getLong("Time")));
                }
            }
            data.items.add(item);
            data.nextId = Math.max(data.nextId, item.id + 1L);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("NextId", this.nextId);
        ListTag list = new ListTag();
        for (Publication item : this.items) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Id", item.id);
            entry.putInt("Type", item.type);
            entry.putUUID("Author", item.authorId);
            entry.putString("AuthorName", item.authorName);
            entry.putString("Icon", item.icon);
            entry.putString("Title", item.title);
            entry.putString("Text", item.text);
            entry.putLong("Created", item.createdAt);
            entry.put("Likes", writeIds(item.likes));
            entry.put("Dislikes", writeIds(item.dislikes));
            ListTag comments = new ListTag();
            for (Publication.Comment comment : item.comments) {
                CompoundTag c = new CompoundTag();
                c.putUUID("Author", comment.authorId());
                c.putString("AuthorName", comment.authorName());
                c.putString("Text", comment.text());
                c.putLong("Time", comment.time());
                comments.add(c);
            }
            entry.put("Comments", comments);
            list.add(entry);
        }
        tag.put("Items", list);
        return tag;
    }

    private static void readIds(ListTag list, java.util.Collection<UUID> out) {
        for (int index = 0; index < list.size(); index++) {
            try {
                out.add(UUID.fromString(list.getString(index)));
            } catch (IllegalArgumentException ignored) {
                // повреждённая запись пропускается
            }
        }
    }

    private static ListTag writeIds(java.util.Collection<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) {
            list.add(StringTag.valueOf(id.toString()));
        }
        return list;
    }
}
