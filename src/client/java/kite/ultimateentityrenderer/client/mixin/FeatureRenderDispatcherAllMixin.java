package kite.ultimateentityrenderer.client.mixin;

//? if <26.1 && >=1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.RenderCompat;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.11 has no separate solid phase: renderAllFeatures runs every feature in turn and then clears the
// submit storage. The instanced draw goes in just before the clear, into a pass opened here the way the
// feature renderers open theirs, with the default uniforms bound.
// ponytail: instanced opaque geometry is therefore drawn after vanilla's translucent entity parts, and it
// targets the main render target (or the colour override when one is set) - verify both in-game.
@Mixin(FeatureRenderDispatcher.class)
public abstract class FeatureRenderDispatcherAllMixin {
	@Inject(
			method = "renderAllFeatures()V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeStorage;clear()V"))
	private void dro$drawInstances(CallbackInfo ci) {
		RenderCompat.drawOnMainTarget();
	}
}
*///?}
