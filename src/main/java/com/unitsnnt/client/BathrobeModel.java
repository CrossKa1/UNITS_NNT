package com.unitsnnt.client;

import com.unitsnnt.UnitsNntMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Модель халата, перенесённая из Blockbench (cloth.bbmodel, текстура 64x64, box UV).
 *
 * <p>Для слота «тело» игра рисует только части body и руки, поэтому воротник и «юбка»
 * (в модели они привязаны к голове и ногам) добавлены в body и стоят неподвижно, как подол.
 * Координаты пересчитаны из Blockbench: y' = 24 - y, ось X зеркалится.</p>
 */
public final class BathrobeModel {

    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(UnitsNntMod.MOD_ID, "bathrobe"), "main");

    private static HumanoidModel<?> cached;

    private BathrobeModel() {
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();

        // Для слота «тело» голова и ноги не рисуются, поэтому оставляем их пустыми.
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));

        // Корпус + воротник + две половины подола.
        root.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(10, 30).addBox(-4.0F, -0.1F, -2.5F, 8.0F, 12.0F, 5.0F)
                        .texOffs(28, 39).addBox(-5.0F, -0.9F, -3.3F, 10.0F, 1.0F, 8.0F)
                        .mirror(true)
                        .texOffs(0, 50).addBox(-4.0F, 11.9F, -2.5F, 4.0F, 9.0F, 5.0F)
                        .mirror(false)
                        .texOffs(0, 50).addBox(0.0F, 11.9F, -2.5F, 4.0F, 9.0F, 5.0F),
                PartPose.ZERO);

        // Рукава.
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                        .texOffs(24, 48).addBox(-3.5F, -2.2F, -2.5F, 5.0F, 11.0F, 5.0F),
                PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                        .mirror(true)
                        .texOffs(24, 48).addBox(-1.5F, -2.2F, -2.5F, 5.0F, 11.0F, 5.0F),
                PartPose.offset(5.0F, 2.0F, 0.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    /** Запечённая модель (создаётся один раз). */
    public static HumanoidModel<?> get() {
        if (cached == null) {
            cached = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
        }
        return cached;
    }
}
