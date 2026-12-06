package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
//? if >=1.21.9 {
import kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector;
//?} else {
/*import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
*///?}
//? if >=1.21.2 {
import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
//?}
import kite.ultimateentityrenderer.client.duck.Ducks;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
//? if >=26.1 {
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
//?}
//? if >=26.3 {
import kite.ultimateentityrenderer.client.instancing.PackReplay;
//?}
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
*///?}
import net.minecraft.client.renderer.entity.DisplayRenderer;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Block displays: instead of letting the vanilla submit reach the feature renderer, record what it
 * would submit once per block state and draw every display of that state with one instanced call.
 *
 * <p>By the time {@code submitInner} runs, {@code DisplayRenderer#submit} has already put the
 * billboard rotation and the interpolated transformation on the stack, so {@code poseStack.last()}
 * is the instance matrix as it stands.
 */
@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
public abstract class BlockDisplayInstancingMixin {

	/** Capturing means calling {@code submitInner} again; this stops that call re-entering us. */
	@Unique
	private static boolean dro$capturing;

	//? if >=1.21.2 {
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V",
			at = @At("RETURN"))
	private void dro$recordKey(
			Display.BlockDisplay entity, BlockDisplayEntityRenderState state, float partialTicks, CallbackInfo ci) {
		Display.BlockDisplay.BlockRenderState block = entity.blockRenderState();
		((DroKeyHolder) state).dro$setKey(block == null ? null : DisplayMeshKey.Block.of(block.blockState()));
	}
	//?}

	//? if >=1.21.9 {
	@Inject(
			method = "submitInner(Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			BlockDisplayEntityRenderState state,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	//?} else if >=1.21.2 {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			BlockDisplayEntityRenderState state,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?} else {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/world/entity/Display$BlockDisplay$BlockRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			Display.BlockDisplay entity,
			Display.BlockDisplay.BlockRenderState sub,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?}
		if (dro$capturing) return;
		DroStats.blockDisplayRendered();

		//? if >=26.3 {
		if (PackReplay.active()) {
			DisplayMeshKey replayKey = ((DroKeyHolder) state).dro$getKey();
			if (!DroConfig.get().instancing.blockDisplays || state.outlineColor != 0 || replayKey == null) return;
			DisplayRenderer.BlockDisplayRenderer renderer = Ducks.cast(this);
			boolean replayed = PackReplay.submit(replayKey, (captureStack, buffers) -> {
				CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
				dro$capturing = true;
				try {
					renderer.submitInner(state, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
				} finally {
					dro$capturing = false;
				}
				return !capture.unsupported();
			}, collector, poseStack, lightCoords);
			if (replayed) {
				DroStats.blockDisplayInstanced();
				ci.cancel();
			}
			return;
		}
		//?}

		if (!DisplayInstancing.isActive()) {
			DisplayInstancing.manager().cache().countSkip("block: instancing inactive");
			return;
		}
		if (!DroConfig.get().instancing.blockDisplays) return;

		// A glowing display is outlined by a separate feature pass our draw does not take part in.
		//? if >=1.21.9 {
		if (state.outlineColor != 0) {
			DisplayInstancing.manager().cache().countSkip("block: glowing");
			return;
		}
		//?} else {
		/*if (bufferSource instanceof OutlineBufferSource) {
			DisplayInstancing.manager().cache().countSkip("block: glowing");
			return;
		}
		*///?}

		//? if >=1.21.2 {
		DisplayMeshKey key = ((DroKeyHolder) state).dro$getKey();
		//?} else {
		/*DisplayMeshKey key = sub == null ? null : DisplayMeshKey.Block.of(sub.blockState());
		*///?}
		if (key == null) {
			DisplayInstancing.manager().cache().countSkip("block: no key");
			return;
		}

		DisplayRenderer.BlockDisplayRenderer self = Ducks.cast(this);

		// Almost always the mesh was decided on an earlier frame; only a first sighting needs a capture built.
		int known = DisplayInstancing.manager().submitKnown(
				key, poseStack.last(), lightCoords, OverlayTexture.NO_OVERLAY, DisplayInstanceManager.NO_TINT, DisplayInstanceManager.NO_TINT);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: DisplayInstancing.manager().submit(
				key,
				(captureStack, buffers) -> {
					//? if >=1.21.9 {
					CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
					dro$capturing = true;
					try {
						self.submitInner(state, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return !capture.unsupported();
					//?} else if >=1.21.2 {
					/*CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.renderInner(state, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return true;
					*///?} else {
					/*CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.renderInner(entity, sub, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, progress);
					} finally {
						dro$capturing = false;
					}
					return true;
					*///?}
				},
				poseStack.last(),
				lightCoords,
				OverlayTexture.NO_OVERLAY,
				DisplayInstanceManager.NO_TINT);

		if (instanced) {
			DroStats.blockDisplayInstanced();
			//? if >=26.1 {
			StaticDisplays.instanced();
			//?}
			ci.cancel();
		}
	}
}
//?}
