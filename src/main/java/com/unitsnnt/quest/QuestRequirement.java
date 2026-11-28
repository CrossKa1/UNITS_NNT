package com.unitsnnt.quest;

/**
 * Один требуемый предмет задания: id предмета ({@code minecraft:oak_log}) и количество.
 */
public record QuestRequirement(String item, int count) {

    public static final int MAX_COUNT = 1_000_000;

    public QuestRequirement {
        count = Math.max(1, Math.min(MAX_COUNT, count));
    }
}
