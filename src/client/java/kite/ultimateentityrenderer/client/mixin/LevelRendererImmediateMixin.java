package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.DeferredNameTags;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.RenderCompat;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.6 to 1.21.8 draw entities straight into a buffer source. The level renderer renders them in one
// method: collection starts at its head (after last frame's draw, before the first display), and the
// instanced draw goes at its tail into a pass opened here on the main target, default uniforms bound.
// ponytail: instanced geometry is drawn before vanilla flushes its own entity batches, so translucent
// ordering against them is whatever the depth buffer gives; verify in-game.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererImmediateMixin {
	@Inject(
			method = "renderEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"
					+ "Lnet/minecraft/client/Camera;Lnet/minecraft/client/DeltaTracker;Ljava/util/List;)V",
			at = @At("HEAD"))
	private void dro$beginFrame(CallbackInfo ci) {
		DisplayInstancing.beginFrame();
	}

	@Inject(
			method = "renderEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"
					+ "Lnet/minecraft/client/Camera;Lnet/minecraft/client/DeltaTracker;Ljava/util/List;)V",
			at = @At("TAIL"))
	private void dro$drawInstances(CallbackInfo ci) {
		RenderCompat.drawOnMainTarget();
		DeferredNameTags.flush();
	}
}
*///?}
//? if >=1.21 && <1.21.2 {
/*import kite.ultimateentityrenderer.client.instancing.DeferredNameTags;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.RenderCompat;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21 and 1.21.1 render the entities inside renderLevel, between its "entities" and "blockentities" profiler
// sections: collection starts where the first begins, and the instanced draw goes where the second does, after
// the entity batches have been flushed. Drawn into whatever target the level has bound, no pass of our own.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererImmediateMixin {
	@Inject(
			method = "renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;"
					+ "Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
			at = @At(value = "CONSTANT", args = "stringValue=entities"))
	private void dro$beginFrame(CallbackInfo ci) {
		DisplayInstancing.beginFrame();
	}

	@Inject(
			method = "renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;"
					+ "Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
			at = @At(value = "CONSTANT", args = "stringValue=blockentities"))
	private void dro$drawInstances(CallbackInfo ci) {
		kite.ultimateentityrenderer.client.instancing.StaticDisplays.flush(kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager());
		RenderCompat.drawOnMainTarget();
		DeferredNameTags.flush();
	}
}
*///?}
