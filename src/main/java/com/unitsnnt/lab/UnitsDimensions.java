package com.unitsnnt.lab;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/**
 * Измерение «Лаборатория» (units_nnt:laboratory): пустой мир, описан в data/units_nnt/dimension*.
 */
public final class UnitsDimensions {

    public static final ResourceKey<Level> LAB =
            ResourceKey.create(Registries.DIMENSION, new ResourceLocation(UnitsNntMod.MOD_ID, "laboratory"));

    /** Предзагрузка: квадрат из 32 x 32 чанков вокруг (0, 0), то есть чанки от -16 до 15 по обеим осям. */
    public static final int PRELOAD_MIN_CHUNK = -16;
    public static final int PRELOAD_MAX_CHUNK = 15;

    private UnitsDimensions() {
    }
}
