package com.unitsnnt.social;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Публикация («Газета») или уведомление. Хранится на сервере.
 */
public final class Publication {

    public static final int TYPE_NEWS = 0;
    public static final int TYPE_NOTICE = 1;

    public static final int MAX_PER_TYPE = 100;
    public static final int MAX_TITLE = 60;
    public static final int MAX_TEXT = 2000;
    public static final int MAX_COMMENT = 1000;
    public static final int MAX_COMMENTS = 100;

    public record Comment(UUID authorId, String authorName, String text, long time) {
    }

    public final long id;
    public final int type;
    public final UUID authorId;
    public final String authorName;
    public final String icon;
    public final String title;
    public final String text;
    public final long createdAt;
    public final Set<UUID> likes = new LinkedHashSet<>();
    public final Set<UUID> dislikes = new LinkedHashSet<>();
    public final List<Comment> comments = new ArrayList<>();

    public Publication(long id, int type, UUID authorId, String authorName, String icon,
                       String title, String text, long createdAt) {
        this.id = id;
        this.type = type;
        this.authorId = authorId;
        this.authorName = authorName;
        this.icon = icon;
        this.title = title;
        this.text = text;
        this.createdAt = createdAt;
    }
}
