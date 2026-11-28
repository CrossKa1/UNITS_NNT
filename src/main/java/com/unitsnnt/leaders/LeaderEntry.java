package com.unitsnnt.leaders;

import java.util.UUID;

/**
 * Строка лидерборда / профиль игрока в том виде, в котором её видит конкретный зритель.
 *
 * @param rank    место в топе (0 — игрок не в списке)
 * @param balance валюта; -1, если игрок скрыл валюту от других
 * @param status  битовая маска: 1 — деактивирован, 2 — скрыт
 */
public record LeaderEntry(UUID id, String name, int rank, long balance, boolean online, int status,
                          int deaths, int quests, int reputation, String naiv, int job) {

    public static final int STATUS_DEACTIVATED = 1;
    public static final int STATUS_HIDDEN = 2;
    public static final int MAX_NAIV = 50;

    public static final String[] JOB_NAMES = {
            "Испытуемый", "Сопровождающий", "Надзиратель", "Робот", "Уволен", "Студент", "Питух"
    };
    /** Голубой, лаймовый, тёмно-синий, зелёный, серый, светло-голубой, белый. */
    public static final int[] JOB_COLORS = {
            0xFF2EC4FF, 0xFFB4F520, 0xFF3A4CE0, 0xFF2EB82E, 0xFF9A9A9A, 0xFF9FE0FF, 0xFFFFFFFF
    };

    public boolean deactivated() {
        return (this.status & STATUS_DEACTIVATED) != 0;
    }

    public boolean hidden() {
        return (this.status & STATUS_HIDDEN) != 0;
    }

    public static int jobColor(int job) {
        return JOB_COLORS[Math.max(0, Math.min(JOB_COLORS.length - 1, job))];
    }

    public static String jobName(int job) {
        return JOB_NAMES[Math.max(0, Math.min(JOB_NAMES.length - 1, job))];
    }

    /** Цвет репутации: 0-25 красный, 25-50 оранжевый, 50-75 жёлтый, 75-100 зелёный, больше 100 фиолетовый. */
    public static int reputationColor(int reputation) {
        if (reputation > 100) {
            return 0xFFC77DFF;
        }
        if (reputation >= 75) {
            return 0xFF55FF55;
        }
        if (reputation >= 50) {
            return 0xFFFFE04A;
        }
        if (reputation >= 25) {
            return 0xFFFFA030;
        }
        return 0xFFFF5555;
    }
}
