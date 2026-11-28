package com.unitsnnt;

import com.unitsnnt.server.QuestService;
import net.minecraft.world.level.GameRules;

/**
 * Игровое правило {@code questqui}: по умолчанию true — хаб квестов доступен всем.
 * При false квесты видят только игроки с OP и игроки в креативе.
 */
public final class UnitsRules {

    public static final GameRules.Key<GameRules.BooleanValue> QUESTQUI = GameRules.register(
            "questqui",
            GameRules.Category.MISC,
            GameRules.BooleanValue.create(true, (server, rule) -> QuestService.onRuleChanged(server)));

    private UnitsRules() {
    }

    /** Достаточно обратиться к классу: правило регистрируется при его загрузке. */
    public static void init() {
    }
}
