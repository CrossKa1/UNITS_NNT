package com.unitsnnt.item;

import com.unitsnnt.UnitsNntMod;
import com.unitsnnt.client.BathrobeModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/**
 * Халат — броня для слота «тело» с собственной моделью (из Blockbench) и текстурой.
 */
public class BathrobeItem extends ArmorItem {

    public BathrobeItem(Properties properties) {
        super(UnitsArmorMaterial.BATHROBE, ArmorItem.Type.CHESTPLATE, properties);
    }

    @Override
    public String getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, String type) {
        return UnitsNntMod.MOD_ID + ":textures/models/armor/bathrobe.png";
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                                                          EquipmentSlot slot, HumanoidModel<?> original) {
                return BathrobeModel.get();
            }
        });
    }
}
