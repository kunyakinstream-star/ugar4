package com.ugar.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Гуманоидная модель (раскладка обычного скина Майнкрафта 64x64).
 * Диев: настоящий скин + все слои одежды, а в руках нож (правая) и розочка (левая),
 * нарисованные по присланным текстурам (текстура 64x128, оружие — в нижней части).
 */
public class UgarHumanoidModel extends EntityModel<UgarHumanoidRenderState> {
	/** Угол, на который повёрнута карточка оружия: остриё спрайта (вправо-вверх) смотрит вдоль руки. */
	private static final float WEAPON_ROT = 2.356F;

	private final ModelPart head;
	private final ModelPart rightArm;
	private final ModelPart leftArm;
	private final ModelPart rightLeg;
	private final ModelPart leftLeg;
	private final boolean armed;

	public UgarHumanoidModel(ModelPart root, boolean armed) {
		super(root);
		this.head = root.getChild("head");
		this.rightArm = root.getChild("right_arm");
		this.leftArm = root.getChild("left_arm");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.armed = armed;
	}

	private static CubeListBuilder box(int u, int v, float x, float y, float z, float w, float h, float d) {
		return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d);
	}

	private static CubeListBuilder layer(int u, int v, float x, float y, float z, float w, float h, float d, float grow) {
		return CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d, new CubeDeformation(grow));
	}

	/** Возвращает {правая рука, левая рука}. */
	private static PartDefinition[] baseBody(MeshDefinition mesh, boolean girl, boolean overlays) {
		PartDefinition root = mesh.getRoot();
		PartDefinition head = root.addOrReplaceChild("head", box(0, 0, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.ZERO);
		PartDefinition body = root.addOrReplaceChild("body", box(16, 16, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F), PartPose.ZERO);
		PartDefinition rArm = root.addOrReplaceChild("right_arm", box(40, 16, -3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-5.0F, 2.0F, 0.0F));
		PartDefinition lArm = root.addOrReplaceChild("left_arm", box(32, 48, -1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(5.0F, 2.0F, 0.0F));
		PartDefinition rLeg = root.addOrReplaceChild("right_leg", box(0, 16, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(-1.9F, 12.0F, 0.0F));
		PartDefinition lLeg = root.addOrReplaceChild("left_leg", box(16, 48, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F), PartPose.offset(1.9F, 12.0F, 0.0F));
		if (girl) {
			head.addOrReplaceChild("tail_r", box(0, 32, -6.0F, -6.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.ZERO);
			head.addOrReplaceChild("tail_l", box(0, 32, 4.0F, -6.0F, -1.0F, 2.0F, 10.0F, 2.0F), PartPose.ZERO);
		}
		if (overlays) { // внешние слои скина: шапка/причёска, куртка, рукава, штаны
			head.addOrReplaceChild("hat", layer(32, 0, -4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, 0.5F), PartPose.ZERO);
			body.addOrReplaceChild("jacket", layer(16, 32, -4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, 0.25F), PartPose.ZERO);
			rArm.addOrReplaceChild("sleeve", layer(40, 32, -3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.25F), PartPose.ZERO);
			lArm.addOrReplaceChild("sleeve", layer(48, 48, -1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.25F), PartPose.ZERO);
			rLeg.addOrReplaceChild("pants", layer(0, 32, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.25F), PartPose.ZERO);
			lLeg.addOrReplaceChild("pants", layer(0, 48, -2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, 0.25F), PartPose.ZERO);
		}
		return new PartDefinition[] {rArm, lArm};
	}

	public static LayerDefinition createDievLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition[] arms = baseBody(mesh, false, true);
		// «карточка» 16x16 спрайта: толщина 1, размер ~11 (отрицательное раздутие уменьшает куб, а текстура остаётся целой)
		CubeDeformation shrink = new CubeDeformation(-2.5F);
		arms[0].addOrReplaceChild("knife",
				CubeListBuilder.create().texOffs(0, 64).addBox(-8.0F, -8.0F, -3.0F, 16.0F, 16.0F, 6.0F, shrink),
				PartPose.offsetAndRotation(-1.0F, 13.0F, 0.0F, 0.0F, 0.0F, WEAPON_ROT));
		arms[1].addOrReplaceChild("rose",
				CubeListBuilder.create().texOffs(0, 88).addBox(-8.0F, -8.0F, -3.0F, 16.0F, 16.0F, 6.0F, shrink),
				PartPose.offsetAndRotation(1.0F, 13.0F, 0.0F, 0.0F, 0.0F, WEAPON_ROT));
		return LayerDefinition.create(mesh, 64, 128);
	}

	public static LayerDefinition createGirlLayer() {
		MeshDefinition mesh = new MeshDefinition();
		baseBody(mesh, true, false);
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(UgarHumanoidRenderState state) {
		super.setupAnim(state);
		float deg = (float) Math.PI / 180.0F;
		this.head.xRot = Mth.clamp(state.xRot, -60.0F, 60.0F) * deg;
		this.head.yRot = Mth.clamp(state.yRot, -50.0F, 50.0F) * deg;

		float pos = state.walkAnimationPos * 0.6662F;
		float amp = state.walkAnimationSpeed;
		this.rightLeg.xRot = Mth.cos(pos) * 1.4F * amp;
		this.leftLeg.xRot = Mth.cos(pos + Mth.PI) * 1.4F * amp;

		float bob = Mth.cos(state.ageInTicks * 0.09F) * 0.05F + 0.05F;
		float swing = state.attackAnim > 0.0F ? Mth.sin(state.attackAnim * Mth.PI) : 0.0F;

		if (this.armed) {
			// агрессивная стойка: руки с оружием выставлены вперёд, при ударе — рубящий взмах
			this.rightArm.xRot = -0.95F + Mth.cos(pos) * 0.3F * amp - swing * 1.3F;
			this.rightArm.yRot = -0.25F + swing * 0.8F;
			this.leftArm.xRot = -0.8F - Mth.cos(pos) * 0.3F * amp - swing * 0.7F;
			this.leftArm.yRot = 0.25F;
		} else {
			this.rightArm.xRot = Mth.cos(pos + Mth.PI) * 1.0F * amp - swing * 1.4F;
			this.leftArm.xRot = Mth.cos(pos) * 1.0F * amp - swing * 1.4F;
			this.rightArm.yRot = 0.0F;
			this.leftArm.yRot = 0.0F;
		}
		this.rightArm.zRot = bob;
		this.leftArm.zRot = -bob;
	}
}
