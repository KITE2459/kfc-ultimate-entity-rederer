package kite.ultimateentityrenderer.client.cache;

/**
 * What the 1.21.x collector inherits so that members one version has and the next lacks need no
 * version condition inside the collector itself (which lives in a commented-out Stonecutter branch).
 */
public abstract class CollectorBase {
	//? if >=1.21.11 {
	//?} else if >=1.21.9 {
	/*// 1.21.9 and 1.21.10 ask every collector to take hitboxes; a display never submits any.
	public void submitHitbox(
			com.mojang.blaze3d.vertex.PoseStack poseStack,
			net.minecraft.client.renderer.entity.state.EntityRenderState state,
			net.minecraft.client.renderer.entity.state.HitboxesRenderState hitboxes) {
	}
	*///?}

	//? if >=26.1 {
	//?} else if >=1.21.11 {
	/*static net.minecraft.client.renderer.SpecialBlockModelRenderer specialBlocks() {
		return net.minecraft.client.Minecraft.getInstance().getModelManager().specialBlockModelRenderer();
	}
	*///?} else if >=1.21.9 {
	/*static net.minecraft.client.renderer.SpecialBlockModelRenderer specialBlocks() {
		return net.minecraft.client.Minecraft.getInstance().getModelManager().specialBlockModelRenderer().get();
	}
	*///?}
}
