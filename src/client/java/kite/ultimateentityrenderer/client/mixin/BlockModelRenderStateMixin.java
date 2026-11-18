package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector;
import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityInstancing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Instances an item frame's frame. Only {@code submitWithZOffset} is hooked - the item frame is the one
 * caller - and only when {@link ItemFrameRendererMixin} has put a key on the state.
 */
@Mixin(BlockModelRenderState.class)
public abstract class BlockModelRenderStateMixin implements DroKeyHolder {

	@Unique
	private DisplayMeshKey dro$key;

	/** Capturing means calling {@code submitWithZOffset} again; this stops that call re-entering us. */
	@Unique
	private static boolean dro$capturing;

	@Override
	public DisplayMeshKey dro$getKey() {
		return dro$key;
	}

	@Override
	public void dro$setKey(DisplayMeshKey key) {
		this.dro$key = key;
	}

	@Inject(
			method = "submitWithZOffset(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			int overlayCoords,
			int outlineColor,
			CallbackInfo ci) {
		if (dro$key == null || dro$capturing) return;
		DroStats.placedEntityRendered();

		BlockModelRenderState self = (BlockModelRenderState) (Object) this;

		// Almost always the mesh was decided on an earlier frame; only a first sighting needs a capture built.
		int known = EntityInstancing.known(
				"frame", DroConfig.get().instancing.placedEntities, dro$key, poseStack.last(), lightCoords, overlayCoords, outlineColor);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: EntityInstancing.submit(
				"frame",
				DroConfig.get().instancing.placedEntities,
				dro$key,
				(captureStack, buffers) -> {
					CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
					dro$capturing = true;
					try {
						self.submitWithZOffset(captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY, 0);
					} finally {
						dro$capturing = false;
					}
					return !capture.unsupported();
				},
				poseStack.last(),
				lightCoords,
				overlayCoords,
				outlineColor);

		if (instanced) {
			DroStats.placedEntityInstanced();
			ci.cancel();
		}
	}
}
//?}
