package kite.ultimateentityrenderer.client.mixin;

//? if >=26.2 {

//? if >=26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
//?} else {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The instanced draw has to go into a render pass that is already open on the world's targets, with
 * projection, fog and lighting bound. Vanilla opens exactly that and hands it to the solid features;
 * Fabric's level events carry no pass, so this is where our draw joins them.
 */
@Mixin(FeatureRenderDispatcher.PreparedFrame.class)
public abstract class PreparedFrameMixin {
	//? if >=26.3 {
	@Inject(method = "executeSolid(Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"))
	private void dro$drawInstances(RenderPass renderPass, CallbackInfo ci) {
		DisplayInstancing.draw(renderPass);
	}

	// Between the loop over each order's texts and the one over translucent blocks and items.
	@Inject(method = "executeTranslucent(Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeStorage;getSubmitsPerOrder()Lit/unimi/dsi/fastutil/ints/Int2ObjectAVLTreeMap;",
			ordinal = 1))
	private void dro$drawTexts(RenderPass renderPass, CallbackInfo ci) {
		DisplayInstancing.drawTexts(renderPass);
	}

	// Only the classic transparency path calls this for the world; the hand and GUI call it too, with nothing pending.
	@Inject(method = "executeTranslucent(Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"))
	private void dro$drawSortedInstances(RenderPass renderPass, CallbackInfo ci) {
		DisplayInstancing.drawTranslucent(renderPass);
	}

	// Improved Transparency's counterpart: the world's feature pass of each stage.
	@Inject(method = "executeOit(Lnet/minecraft/client/renderer/oit/OitStage;Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"))
	private void dro$drawOitInstances(net.minecraft.client.renderer.oit.OitStage stage, RenderPass renderPass, CallbackInfo ci) {
		DisplayInstancing.drawOit(stage.ordinal(), renderPass);
	}

	// Vanilla opens its see-through pass only when something asked for one.
	@Inject(method = "hasAnySeeThrough()Z", at = @At("RETURN"), cancellable = true)
	private void dro$needSeeThroughPass(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
		if (DisplayInstancing.hasSeeThrough()) cir.setReturnValue(true);
	}

	@Inject(method = "executeSeeThrough(Lcom/mojang/renderpearl/api/commands/RenderPass;)V", at = @At("RETURN"))
	private void dro$drawSeeThroughInstances(RenderPass renderPass, CallbackInfo ci) {
		DisplayInstancing.drawSeeThrough(renderPass);
	}
	//?} else {
	/*// Before 26.3 the solid phase is handed no pass: each feature opens its own on the world's targets.
	// So this opens one the same way, with the default uniforms bound, once the solid features are down.
	// ponytail: targets the main render target; entities drawn
	// into another target (item entity target under Fabulous graphics) are not handled - verify in-game.
	@Inject(method = "executeSolid()V", at = @At("RETURN"))
	private void dro$drawInstances(CallbackInfo ci) {
		// The GUI draws its item icons through here too, into a texture of its own size: that is not the world.
		if (com.mojang.blaze3d.systems.RenderSystem.outputColorTextureOverride != null) return;
		com.mojang.blaze3d.pipeline.RenderTarget target = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget();
		com.mojang.blaze3d.textures.GpuTextureView color = target.getColorTextureView();
		try (RenderPass pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "Display instancing", color, java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
			DisplayInstancing.draw(pass);
		}
	}

	@Inject(method = "executeTranslucent()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeStorage;getSubmitsPerOrder()Lit/unimi/dsi/fastutil/ints/Int2ObjectAVLTreeMap;",
			ordinal = 1))
	private void dro$drawTexts(CallbackInfo ci) {
		if (com.mojang.blaze3d.systems.RenderSystem.outputColorTextureOverride != null) return;
		com.mojang.blaze3d.pipeline.RenderTarget target = net.minecraft.client.Minecraft.getInstance().gameRenderer.mainRenderTarget();
		com.mojang.blaze3d.textures.GpuTextureView color = target.getColorTextureView();
		try (RenderPass pass = com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().createRenderPass(
				() -> "Display instancing, text", color, java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
			DisplayInstancing.drawTexts(pass);
		}
	}

	@Inject(method = "executeTranslucent()V", at = @At("RETURN"))
	private void dro$drawSortedInstances(CallbackInfo ci) {
		DisplayInstancing.drawTranslucent();
	}
	*///?}
}
//?}
