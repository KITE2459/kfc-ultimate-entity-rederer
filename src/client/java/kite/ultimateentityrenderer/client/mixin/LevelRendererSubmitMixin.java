package kite.ultimateentityrenderer.client.mixin;

//? if <26.1 && >=1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.11 has no end-of-extraction event either. The level renderer submits its entities in one method,
// so collection starts at its head: after last frame's draw, before the first display is submitted.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSubmitMixin {
	@Inject(
			method = "submitEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/state/LevelRenderState;"
					+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
			at = @At("HEAD"))
	private void dro$beginFrame(CallbackInfo ci) {
		DisplayInstancing.beginFrame();
	}
}
*///?}
