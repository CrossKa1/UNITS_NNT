package com.unitsnnt.item;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Материал халата. Защита минимальная (это в первую очередь одежда), прочность как у кожаной вещи.
 */
public enum UnitsArmorMaterial implements ArmorMaterial {
    BATHROBE(UnitsNntMod.MOD_ID + ":bathrobe", 40, 1, 10);

    private final String name;
    private final int durability;
    private final int defense;
    private final int enchantability;

    UnitsArmorMaterial(String name, int durability, int defense, int enchantability) {
        this.name = name;
        this.durability = durability;
        this.defense = defense;
        this.enchantability = enchantability;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return this.durability;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return this.defense;
    }

    @Override
    public int getEnchantmentValue() {
        return this.enchantability;
    }

    @Override
    public SoundEvent getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_LEATHER;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(Items.WHITE_WOOL);
    }

    @Override
    public String getName() {
        return this.name;
    }

    @Override
    public float getToughness() {
        return 0.0F;
    }

    @Override
    public float getKnockbackResistance() {
        return 0.0F;
    }
}
