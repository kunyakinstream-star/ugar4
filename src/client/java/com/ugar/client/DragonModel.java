package com.ugar.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/** Большой дракон: шея, голова с рогами и клыками, перепончатые крылья, хвост с шипом, спинные шипы, лапы. Текстура 128x128. */
public class DragonModel extends EntityModel<DragonRenderState> {
	private final ModelPart neck;
	private final ModelPart head;
	private final ModelPart jaw;
	private final ModelPart leftWing;
	private final ModelPart rightWing;
	private final ModelPart tail;
	private final ModelPart tail2;
	private final ModelPart tail3;
	private final ModelPart[] legs = new ModelPart[4];

	public DragonModel(ModelPart root) {
		super(root);
		this.neck = root.getChild("neck");
		this.head = root.getChild("head");
		this.jaw = this.head.getChild("jaw");
		this.leftWing = root.getChild("left_wing");
		this.rightWing = root.getChild("right_wing");
		this.tail = root.getChild("tail");
		this.tail2 = this.tail.getChild("tail2");
		this.tail3 = this.tail2.getChild("tail3");
		this.legs[0] = root.getChild("leg_fl");
		this.legs[1] = root.getChild("leg_fr");
		this.legs[2] = root.getChild("leg_bl");
		this.legs[3] = root.getChild("leg_br");
	}

	private static CubeListBuilder b(int u, int v) {
		return CubeListBuilder.create().texOffs(u, v);
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		PartDefinition body = root.addOrReplaceChild("body",
				b(0, 0).addBox(-6.0F, -4.5F, -12.0F, 12.0F, 9.0F, 24.0F), PartPose.offset(0.0F, 18.0F, 0.0F));
		body.addOrReplaceChild("spikes", b(96, 72)
				.addBox(-1.0F, -7.5F, -9.0F, 2.0F, 3.0F, 2.0F)
				.addBox(-1.0F, -7.5F, -4.0F, 2.0F, 3.0F, 2.0F)
				.addBox(-1.0F, -7.5F, 1.0F, 2.0F, 3.0F, 2.0F)
				.addBox(-1.0F, -7.5F, 6.0F, 2.0F, 3.0F, 2.0F), PartPose.ZERO);

		root.addOrReplaceChild("neck", b(72, 0).addBox(-3.0F, -3.0F, -10.0F, 6.0F, 6.0F, 10.0F),
				PartPose.offsetAndRotation(0.0F, 16.0F, -11.0F, -0.6F, 0.0F, 0.0F));

		PartDefinition head = root.addOrReplaceChild("head", b(0, 34).addBox(-4.0F, -3.5F, -8.0F, 8.0F, 7.0F, 8.0F),
				PartPose.offsetAndRotation(0.0F, 10.4F, -19.0F, 0.3F, 0.0F, 0.0F));
		head.addOrReplaceChild("snout", b(34, 34).addBox(-3.0F, -2.0F, -6.0F, 6.0F, 3.0F, 6.0F), PartPose.offset(0.0F, 0.5F, -8.0F));
		head.addOrReplaceChild("teeth_top", b(86, 34)
				.addBox(-3.0F, 1.0F, -6.0F, 1.0F, 2.0F, 1.0F)
				.addBox(2.0F, 1.0F, -6.0F, 1.0F, 2.0F, 1.0F)
				.addBox(-3.0F, 1.0F, -3.0F, 1.0F, 2.0F, 1.0F)
				.addBox(2.0F, 1.0F, -3.0F, 1.0F, 2.0F, 1.0F), PartPose.offset(0.0F, 0.5F, -8.0F));
		PartDefinition jaw = head.addOrReplaceChild("jaw", b(60, 34).addBox(-3.0F, 0.0F, -6.0F, 6.0F, 2.0F, 6.0F), PartPose.offset(0.0F, 1.5F, -8.0F));
		jaw.addOrReplaceChild("teeth_low", b(86, 34)
				.addBox(-3.0F, -2.0F, -6.0F, 1.0F, 2.0F, 1.0F)
				.addBox(2.0F, -2.0F, -6.0F, 1.0F, 2.0F, 1.0F), PartPose.ZERO);
		head.addOrReplaceChild("horn_l", b(92, 34).addBox(2.5F, -7.0F, -1.0F, 1.0F, 4.0F, 1.0F), PartPose.rotation(-0.5F, 0.0F, 0.0F));
		head.addOrReplaceChild("horn_r", b(92, 34).addBox(-3.5F, -7.0F, -1.0F, 1.0F, 4.0F, 1.0F), PartPose.rotation(-0.5F, 0.0F, 0.0F));

		PartDefinition lw = root.addOrReplaceChild("left_wing", b(0, 50).addBox(0.0F, -1.0F, -1.0F, 22.0F, 2.0F, 2.0F), PartPose.offset(6.0F, 13.0F, -6.0F));
		lw.addOrReplaceChild("membrane", b(0, 56).addBox(1.0F, -0.5F, -1.0F, 21.0F, 1.0F, 14.0F), PartPose.ZERO);
		PartDefinition rw = root.addOrReplaceChild("right_wing", b(0, 50).addBox(-22.0F, -1.0F, -1.0F, 22.0F, 2.0F, 2.0F), PartPose.offset(-6.0F, 13.0F, -6.0F));
		rw.addOrReplaceChild("membrane", b(0, 56).addBox(-22.0F, -0.5F, -1.0F, 21.0F, 1.0F, 14.0F), PartPose.ZERO);

		PartDefinition tail = root.addOrReplaceChild("tail", b(0, 72).addBox(-3.0F, -3.0F, 0.0F, 6.0F, 6.0F, 12.0F), PartPose.offset(0.0F, 18.0F, 12.0F));
		PartDefinition tail2 = tail.addOrReplaceChild("tail2", b(40, 72).addBox(-2.0F, -2.0F, 0.0F, 4.0F, 4.0F, 12.0F), PartPose.offset(0.0F, 0.0F, 12.0F));
		tail2.addOrReplaceChild("tail3", b(76, 72).addBox(-1.0F, -4.0F, 0.0F, 2.0F, 8.0F, 6.0F), PartPose.offset(0.0F, 0.0F, 12.0F));

		root.addOrReplaceChild("leg_fl", b(108, 72).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(4.5F, 21.0F, -7.0F));
		root.addOrReplaceChild("leg_fr", b(108, 72).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(-4.5F, 21.0F, -7.0F));
		root.addOrReplaceChild("leg_bl", b(108, 72).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(4.5F, 21.0F, 7.0F));
		root.addOrReplaceChild("leg_br", b(108, 72).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 7.0F, 3.0F), PartPose.offset(-4.5F, 21.0F, 7.0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(DragonRenderState state) {
		super.setupAnim(state);
		float deg = (float) Math.PI / 180.0F;
		float t = state.ageInTicks;
		float flap = Mth.cos(t * 0.45F) * 0.65F;
		this.leftWing.zRot = -0.2F + flap;      // положительный угол = крыло вниз, отрицательный = вверх
		this.rightWing.zRot = 0.2F - flap;
		this.head.xRot = 0.3F + Mth.clamp(state.xRot, -45.0F, 45.0F) * deg * 0.5F;
		this.head.yRot = Mth.clamp(state.yRot, -45.0F, 45.0F) * deg;
		this.jaw.xRot = 0.1F + (Mth.sin(t * 0.15F) + 1.0F) * 0.12F;
		this.neck.yRot = Mth.cos(t * 0.1F) * 0.08F;
		this.tail.yRot = Mth.cos(t * 0.18F) * 0.3F;
		this.tail2.yRot = Mth.cos(t * 0.18F + 0.8F) * 0.35F;
		this.tail3.yRot = Mth.cos(t * 0.18F + 1.6F) * 0.4F;
		for (int i = 0; i < this.legs.length; i++) {
			this.legs[i].xRot = 0.6F + Mth.sin(t * 0.2F + i) * 0.15F;
		}
	}
}
