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
import net.minecraft.client.renderer.entity.state.ItemDisplayEntityRenderState;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Item displays go through the same instancing path as block displays. The capture re-runs the
 * vanilla {@code submitInner} against a recording collector, so whatever the item model resolved to -
 * layers, tints, block models rendered as items, heads - is captured without this code understanding
 * any of it.
 *
 * <p>The key is the stack (item, count, components) plus the display context, recorded at extraction
 * because the entity is gone by submission.
 */
@Mixin(DisplayRenderer.ItemDisplayRenderer.class)
public abstract class ItemDisplayInstancingMixin {

	@Unique
	private static boolean dro$capturing;

	//? if >=1.21.2 {
	@Unique
	private static boolean dro$empty(ItemDisplayEntityRenderState state) {
		//? if >=1.21.4 {
		return state.item.isEmpty();
		//?} else {
		/*return state.itemModel == null;
		*///?}
	}

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Display$ItemDisplay;Lnet/minecraft/client/renderer/entity/state/ItemDisplayEntityRenderState;F)V",
			at = @At("RETURN"))
	private void dro$recordKey(
			Display.ItemDisplay entity, ItemDisplayEntityRenderState state, float partialTicks, CallbackInfo ci) {
		Display.ItemDisplay.ItemRenderState item = entity.itemRenderState();
		DisplayMeshKey key = null;
		// An animated model cannot be baked: it would freeze. One that reads the world (a compass) changes its key.
		//? if >=1.21.6 {
		if (item != null && !state.item.isEmpty()
				&& !kite.ultimateentityrenderer.client.instancing.ItemEntityKeys.animated(state.item)) {
		//?} else {
		/*// ponytail: 1.21.5 has no animated flag on the render state, so the items whose models read the world
		// are listed; a resource pack that gives another item a time or compass model would freeze.
		if (item != null && !dro$empty(state)
				&& !item.itemStack().is(net.minecraft.world.item.Items.CLOCK)
				&& !item.itemStack().is(net.minecraft.world.item.Items.COMPASS)
				&& !item.itemStack().is(net.minecraft.world.item.Items.RECOVERY_COMPASS)) {
		*///?}
			//? if >=1.21.6 {
			key = DisplayMeshKey.Item.of(item.itemStack(), item.itemTransform(), state.item);
			//?} else {
			/*key = DisplayMeshKey.Item.of(item.itemStack(), item.itemTransform());
			*///?}
		}
		((DroKeyHolder) state).dro$setKey(key);
	}
	//?}

	//? if >=1.21.9 {
	@Inject(
			method = "submitInner(Lnet/minecraft/client/renderer/entity/state/ItemDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			ItemDisplayEntityRenderState state,
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	//?} else if >=1.21.2 {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/client/renderer/entity/state/ItemDisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			ItemDisplayEntityRenderState state,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?} else {
	/*@Inject(
			method = "renderInner(Lnet/minecraft/world/entity/Display$ItemDisplay;Lnet/minecraft/world/entity/Display$ItemDisplay$ItemRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			Display.ItemDisplay entity,
			Display.ItemDisplay.ItemRenderState sub,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			float progress,
			CallbackInfo ci) {
	*///?}
		if (dro$capturing) return;
		DroStats.itemDisplayRendered();

		//? if >=26.3 {
		if (PackReplay.active()) {
			DisplayMeshKey replayKey = ((DroKeyHolder) state).dro$getKey();
			if (!DroConfig.get().instancing.itemDisplays || state.outlineColor != 0 || replayKey == null) return;
			DisplayRenderer.ItemDisplayRenderer renderer = Ducks.cast(this);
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
				DroStats.itemDisplayInstanced();
				ci.cancel();
			}
			return;
		}
		//?}

		if (!DisplayInstancing.isActive()) {
			DisplayInstancing.manager().cache().countSkip("item: instancing inactive");
			return;
		}
		if (!DroConfig.get().instancing.itemDisplays) return;
		//? if >=1.21.9 {
		if (state.outlineColor != 0) {
			DisplayInstancing.manager().cache().countSkip("item: glowing");
			return;
		}
		//?} else {
		/*if (bufferSource instanceof OutlineBufferSource) {
			DisplayInstancing.manager().cache().countSkip("item: glowing");
			return;
		}
		*///?}
		//? if >=1.21.2 {
		if (dro$empty(state)) {
		//?} else {
		/*if (sub == null || sub.itemStack().isEmpty()) {
		*///?}
			DisplayInstancing.manager().cache().countSkip("item: empty");
			return;
		}

		//? if >=1.21.2 {
		DisplayMeshKey key = ((DroKeyHolder) state).dro$getKey();
		//?} else {
		/*// ponytail: the clock and the compass read the world, so they are left to the vanilla renderer.
		DisplayMeshKey key = sub.itemStack().is(net.minecraft.world.item.Items.CLOCK)
				|| sub.itemStack().is(net.minecraft.world.item.Items.COMPASS)
				|| sub.itemStack().is(net.minecraft.world.item.Items.RECOVERY_COMPASS)
				? null
				: DisplayMeshKey.Item.of(sub.itemStack(), sub.itemTransform());
		*///?}
		if (key == null) {
			DisplayInstancing.manager().cache().countSkip("item: animated or no key");
			return;
		}

		DisplayRenderer.ItemDisplayRenderer self = Ducks.cast(this);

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
			DroStats.itemDisplayInstanced();
			//? if >=26.1 {
			StaticDisplays.instanced();
			//?}
			ci.cancel();
		}
	}
}
//?}
