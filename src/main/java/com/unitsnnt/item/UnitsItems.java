package com.unitsnnt.item;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * Предметы мода: лапша (еда), халат (броня для слота «тело») и чип ночного зрения.
 * В креатив-инвентарь они не добавляются — выдаются только командой /give.
 */
public final class UnitsItems {

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, UnitsNntMod.MOD_ID);

    /** 1 «бар» голода = одна иконка окорока = 2 очка голода. */
    public static final int NOODLES_HUNGER_POINTS = 2;
    /** 3 «бара» сытости = 3 иконки = 6 очков насыщения. */
    public static final float NOODLES_SATURATION_POINTS = 6.0F;

    public static final RegistryObject<Item> NOODLES = ITEMS.register("noodles", () -> new Item(
            new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(NOODLES_HUNGER_POINTS)
                    // насыщение = nutrition * saturationMod * 2
                    .saturationMod(NOODLES_SATURATION_POINTS / (NOODLES_HUNGER_POINTS * 2.0F))
                    .build())));

    public static final RegistryObject<Item> BATHROBE = ITEMS.register("bathrobe",
            () -> new BathrobeItem(new Item.Properties()));

    /** Чип ночного зрения: вставляется в слот во вкладке «Улучшения». ID: units_nnt:nightvision_chip. */
    public static final RegistryObject<Item> NIGHTVISION_CHIP = ITEMS.register("nightvision_chip",
            () -> new Item(new Item.Properties().stacksTo(16)));

    private UnitsItems() {
    }
}
