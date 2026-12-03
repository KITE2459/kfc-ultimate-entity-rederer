package kite.ultimateentityrenderer.client.mixin;

//? if <26.1 && >=1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.RenderCompat;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.11 has no separate solid phase: renderAllFeatures runs every feature in turn and then clears the
// submit storage. Our depth-writing geometry goes in before the first models (after the shadows), so that
// vanilla's translucent geometry - a name tag's backdrop - blends over it; the rest goes in just before the
// clear. Both open a pass here the way the feature renderers open theirs, with the default uniforms bound.
// ponytail: it targets the main render target (or the colour override when one is set), also under Fabulous.
@Mixin(FeatureRenderDispatcher.class)
public abstract class FeatureRenderDispatcherAllMixin {
	@Inject(
			method = "renderAllFeatures()V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer;render("
					+ "Lnet/minecraft/client/renderer/SubmitNodeCollection;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"
					+ "Lnet/minecraft/client/renderer/OutlineBufferSource;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;)V"))
	private void dro$drawOpaqueInstances(CallbackInfo ci) {
		DisplayInstancing.drawEarly();
	}

	@Inject(
			method = "renderAllFeatures()V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeStorage;clear()V"))
	private void dro$drawInstances(CallbackInfo ci) {
		RenderCompat.drawOnMainTarget();
	}
}
*///?}
