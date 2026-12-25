package kite.ultimateentityrenderer.client.mixin;

//? if <26.2 && >=26.1 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.1 has no per-frame object to hang the draw on and hands the solid features no pass: each feature
// renderer opens its own on the world's targets. So this opens one the same way, with the default
// uniforms bound, once the solid features are down, and the instanced draw goes into it.
// ponytail: targets the main render target; entities drawn into
// another target are not handled - verify in-game.
@Mixin(FeatureRenderDispatcher.class)
public abstract class FeatureRenderDispatcherMixin {
	@Inject(method = "renderSolidFeatures()V", at = @At("RETURN"))
	private void dro$drawInstances(CallbackInfo ci) {
		// The GUI draws its item icons through here too, into a texture of its own: that is not the world.
		if (RenderSystem.outputColorTextureOverride != null) return;
		// The instance records go into a buffer written with a command a pass in progress does not allow.
		DisplayInstancing.prepare();
		RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
		GpuTextureView color = target.getColorTextureView();
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "Display instancing", color, OptionalInt.empty(), target.getDepthTextureView(), OptionalDouble.empty())) {
			RenderSystem.bindDefaultUniforms(pass);
			DisplayInstancing.draw(pass);
		}
	}
}
*///?}
