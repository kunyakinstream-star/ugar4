package com.ugar.client;

import com.ugar.entity.AnimeGirlEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

public class UgarHumanoidRenderer<T extends Mob> extends MobRenderer<T, UgarHumanoidRenderState, UgarHumanoidModel> {
	private final Identifier[] textures;

	public UgarHumanoidRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, boolean armed, Identifier[] textures, float shadow) {
		super(context, new UgarHumanoidModel(context.bakeLayer(layer), armed), shadow);
		this.textures = textures;
	}

	@Override
	public UgarHumanoidRenderState createRenderState() {
		return new UgarHumanoidRenderState();
	}

	@Override
	public Identifier getTextureLocation(UgarHumanoidRenderState state) {
		int i = Math.max(0, Math.min(this.textures.length - 1, state.variant));
		return this.textures[i];
	}

	@Override
	public void extractRenderState(T entity, UgarHumanoidRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.attackAnim = entity.getAttackAnim(partialTick);
		state.variant = entity instanceof AnimeGirlEntity girl ? girl.getVariant() : 0;
	}
}
