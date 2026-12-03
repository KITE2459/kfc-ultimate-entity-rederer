package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ThrownTridentRenderer;
import net.minecraft.client.renderer.entity.state.ThrownTridentRenderState;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The same as {@link FoilLayerGlintMixin} for an enchanted trident in flight. */
@Mixin(ThrownTridentRenderer.class)
public abstract class ThrownTridentGlintMixin {
	@Inject(method = "submit", at = @At("HEAD"))
	private void dro$noteGlintPass(ThrownTridentRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState camera, CallbackInfo ci) {
		EntityModelInstancing.glintPassFollows = state.isFoil;
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void dro$done(ThrownTridentRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState camera, CallbackInfo ci) {
		EntityModelInstancing.glintPassFollows = false;
	}
}
//?}
