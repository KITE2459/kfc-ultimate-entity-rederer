package kite.ultimateentityrenderer.client.mixin;

//? if <26.2 && >=26.1 {
/*import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.1 has no end-of-extraction event. The level renderer submits its entities in one method, so
// collection starts at its head: after last frame's draw, before the first display is submitted.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Inject(
			method = "submitEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/state/level/LevelRenderState;"
					+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
			at = @At("HEAD"))
	private void dro$beginFrame(CallbackInfo ci) {
		DisplayInstancing.beginFrame();
	}

	// The main pass: right after vanilla's translucent features are flushed, before translucent terrain.
	@Inject(method = "lambda$addMainPass$0", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/OutlineBufferSource;endOutlineBatch()V"))
	private void dro$drawSortedInstances(CallbackInfo ci) {
		DisplayInstancing.drawTranslucent();
	}
}
*///?}
