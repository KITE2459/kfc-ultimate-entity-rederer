package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
//? if >=1.21.9 {
import kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector;
//?} else {
/*import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
*///?}
import kite.ultimateentityrenderer.client.duck.DroHeldItem;
import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
//? if >=1.21.4 {
import kite.ultimateentityrenderer.client.instancing.HeldItemKeys;
//?}
import kite.ultimateentityrenderer.client.duck.Ducks;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
*///?}
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Instances an item's mesh wherever an extractor has tagged the render state with a key.
 *
 * <p>Nothing is tagged by default, so every other user of {@code ItemStackRenderState} - hands, item
 * frames, display entities, which have their own path - goes straight through. Today only dropped items
 * set a key (see {@link ItemEntityRendererMixin}).
 *
 * <p>The hook sits on {@code submit} rather than on the entity renderer because a stack draws several
 * copies, each at a pose of its own, and every one of them is a call to this method: the pose stack
 * handed in is that copy's matrix, and replaying the call with an identity stack captures the item
 * model with its own display transform and nothing else.
 */
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin implements DroKeyHolder, DroHeldItem
		//? if >=1.21.6 {
		, kite.ultimateentityrenderer.client.duck.DroModelIdentity
		//?}
{

	//? if >=1.21.6 {
	@Unique
	private long dro$identity;

	@Override
	public long dro$modelIdentity() {
		return dro$identity;
	}

	@Inject(method = "clear", at = @At("HEAD"))
	private void dro$forgetIdentity(CallbackInfo ci) {
		dro$identity = 0;
	}

	// ponytail: a 64-bit hash of the elements, not the list; equal looks must give equal elements, which
	// vanilla's icon cache already relies on.
	@Inject(method = "appendModelIdentityElement", at = @At("HEAD"))
	private void dro$noteIdentity(Object element, CallbackInfo ci) {
		dro$identity = dro$identity * 0x100000001b3L ^ element.hashCode();
	}
	//?}

	@Unique
	private DisplayMeshKey dro$key;

	/** Set on the states an armed entity holds in its hands; see {@link DroHeldItem}. */
	@Unique
	private boolean dro$held;

	/** The key this state derived last time it was submitted as a held item. */
	@Unique
	private DisplayMeshKey dro$heldKey;

	@Override
	public void dro$markHeld() {
		this.dro$held = true;
	}

	/** Capturing means calling {@code submit} again; this stops that call re-entering us. */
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

	//? if >=1.21.9 {
	@Inject(
			method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int lightCoords,
			int overlayCoords,
			int outlineColor,
			CallbackInfo ci) {
	//?} else {
	/*@Inject(
			method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$instance(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int lightCoords,
			int overlayCoords,
			CallbackInfo ci) {
		int outlineColor = bufferSource instanceof OutlineBufferSource ? 1 : 0;
	*///?}
		if (dro$capturing) return;

		DisplayMeshKey key = dro$key;
		boolean enabled = DroConfig.get().instancing.itemEntities;
		//? if >=1.21.4 {
		if (key == null && dro$held) {
			// Not tagged at extraction: a held item's key comes from the model it resolved to.
			enabled = DroConfig.get().instancing.heldItems;
			if (!enabled || !DisplayInstancing.isActive()) return;
			// Handing back last frame's key lets an unchanged item reuse it instead of building a new one.
			key = HeldItemKeys.derive(Ducks.cast(this), dro$heldKey);
			dro$heldKey = key;
			if (key == null) {
				DisplayInstancing.manager().cache().countSkip("held item: glint or animated");
				return;
			}
		}
		//?}
		if (key == null) return;
		DroStats.itemEntityRendered();

		if (!DisplayInstancing.isActive()) {
			DisplayInstancing.manager().cache().countSkip("item entity: instancing inactive");
			return;
		}
		if (!enabled) return;

		// A glowing item is outlined by a separate feature pass our draw does not take part in.
		if (outlineColor != 0) {
			DisplayInstancing.manager().cache().countSkip("item entity: glowing");
			return;
		}

		ItemStackRenderState self = Ducks.cast(this);

		// Almost always the mesh was decided on an earlier frame; only a first sighting needs a capture built.
		int known = DisplayInstancing.manager().submitKnown(
				key, poseStack.last(), lightCoords, overlayCoords, DisplayInstanceManager.NO_TINT, DisplayInstanceManager.NO_TINT);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: DisplayInstancing.manager().submit(
				key,
				(captureStack, buffers) -> {
					//? if >=1.21.9 {
					CapturingSubmitNodeCollector capture = new CapturingSubmitNodeCollector(buffers);
					dro$capturing = true;
					try {
						self.submit(captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY, 0);
					} finally {
						dro$capturing = false;
					}
					return !capture.unsupported();
					//?} else {
					/*CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.render(captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY);
					} finally {
						dro$capturing = false;
					}
					return true;
					*///?}
				},
				poseStack.last(),
				lightCoords,
				overlayCoords,
				DisplayInstanceManager.NO_TINT);

		if (instanced) {
			DroStats.itemEntityInstanced();
			ci.cancel();
		}
	}
}
//?}
