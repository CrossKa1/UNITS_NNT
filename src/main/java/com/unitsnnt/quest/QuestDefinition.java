package com.unitsnnt.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Описание задания из конфига: заголовок, описание, иконка, предметы для сдачи, награда
 * список игроков, которым задание показывается (пусто — всем) и категория: основное или побочное.
 * Неизменяемая запись; любые правки создают новый объект через {@code with...}.
 */
public record QuestDefinition(String id, String title, String description, String icon, long reward,
                              List<QuestRequirement> requirements, List<String> visibleTo, boolean main) {

    public static final Pattern ID_PATTERN = Pattern.compile("[A-Za-z0-9_.-]{1,32}");

    public static final int MAX_ID_LENGTH = 32;
    public static final int MAX_TITLE_LENGTH = 256;
    public static final int MAX_DESCRIPTION_LENGTH = 2048;
    public static final int MAX_ICON_LENGTH = 100;
    public static final int MAX_REQUIREMENTS = 12;
    public static final int MAX_VISIBLE_NAMES = 64;
    public static final long MAX_REWARD = 1_000_000_000L;

    public QuestDefinition {
        id = QuestText.clamp(id, MAX_ID_LENGTH);
        title = QuestText.clamp(title, MAX_TITLE_LENGTH);
        description = QuestText.clamp(description, MAX_DESCRIPTION_LENGTH);
        icon = QuestText.clamp(icon, MAX_ICON_LENGTH);
        reward = Math.max(0L, Math.min(MAX_REWARD, reward));

        List<QuestRequirement> source = requirements == null ? List.of() : requirements;
        requirements = List.copyOf(source.size() > MAX_REQUIREMENTS ? source.subList(0, MAX_REQUIREMENTS) : source);

        List<String> names = new ArrayList<>();
        if (visibleTo != null) {
            for (String name : visibleTo) {
                String normalized = name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
                if (!normalized.isEmpty() && !names.contains(normalized) && names.size() < MAX_VISIBLE_NAMES) {
                    names.add(normalized);
                }
            }
        }
        visibleTo = List.copyOf(names);
    }

    /** Пустой список означает «всем». */
    public boolean isVisibleTo(String playerName) {
        return this.visibleTo.isEmpty()
                || (playerName != null && this.visibleTo.contains(playerName.toLowerCase(Locale.ROOT)));
    }

    public QuestDefinition withTitle(String newTitle) {
        return new QuestDefinition(this.id, newTitle, this.description, this.icon, this.reward,
                this.requirements, this.visibleTo, this.main);
    }

    public QuestDefinition withDescription(String newDescription) {
        return new QuestDefinition(this.id, this.title, newDescription, this.icon, this.reward,
                this.requirements, this.visibleTo, this.main);
    }

    public QuestDefinition withReward(long newReward) {
        return new QuestDefinition(this.id, this.title, this.description, this.icon, newReward,
                this.requirements, this.visibleTo, this.main);
    }

    public QuestDefinition withRequirements(List<QuestRequirement> newRequirements) {
        return new QuestDefinition(this.id, this.title, this.description, this.icon, this.reward,
                newRequirements, this.visibleTo, this.main);
    }

    public QuestDefinition withMain(boolean newMain) {
        return new QuestDefinition(this.id, this.title, this.description, this.icon, this.reward,
                this.requirements, this.visibleTo, newMain);
    }
}
