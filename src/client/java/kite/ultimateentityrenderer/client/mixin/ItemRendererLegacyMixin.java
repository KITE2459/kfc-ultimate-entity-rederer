package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.4 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingBufferSource;
import kite.ultimateentityrenderer.client.duck.Ducks;
import kite.ultimateentityrenderer.client.instancing.DisplayInstanceManager;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.EntityItemScope;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Dropped items, thrown items and framed items on 1.21 to 1.21.3, instanced from inside ItemRenderer.render
// while EntityItemScope says an entity renderer of those is running (see the three scope mixins). Items held by
// an entity are the third-person hand contexts inside an entity renderer; the first-person hand uses its own
// contexts and is never inside one.
@Mixin(ItemRenderer.class)
public abstract class ItemRendererLegacyMixin {

	@Unique
	private static boolean dro$capturing;

	@Inject(
			method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;"
					+ "Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
			at = @At("HEAD"),
			cancellable = true,
			require = 0)
	private void dro$instance(
			ItemStack stack,
			ItemDisplayContext context,
			boolean leftHand,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int light,
			int overlay,
			BakedModel model,
			CallbackInfo ci) {
		if (dro$capturing) return;
		boolean held = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
		if (held) {
			if (!PartModelInstancing.inEntity() || !DroConfig.get().instancing.heldItems) return;
		} else if (!EntityItemScope.active() || (context != ItemDisplayContext.GROUND && context != ItemDisplayContext.FIXED)) {
			return;
		}
		DroStats.itemEntityRendered();

		if (!DisplayInstancing.isActive()) {
			DisplayInstancing.manager().cache().countSkip("item entity: instancing inactive");
			return;
		}
		if (!held && !DroConfig.get().instancing.itemEntities) return;
		if (bufferSource instanceof OutlineBufferSource) {
			DisplayInstancing.manager().cache().countSkip("item entity: glowing");
			return;
		}
		// ponytail: no animated flag here, so the items whose models read the world are listed by name. A glint
		// is its own layer with a texture matrix, which is not reproduced.
		if (stack.isEmpty() || stack.hasFoil() || stack.is(Items.CLOCK) || stack.is(Items.COMPASS) || stack.is(Items.RECOVERY_COMPASS)) {
			DisplayInstancing.manager().cache().countSkip("item entity: glint or animated");
			return;
		}

		ItemRenderer self = Ducks.cast(this);
		DisplayMeshKey.Item item = DisplayMeshKey.Item.of(stack, context);
		DisplayMeshKey key = held ? new DisplayMeshKey.HeldModel(item, model, leftHand) : item;

		int known = DisplayInstancing.manager().submitKnown(
				key, poseStack.last(), light, overlay, DisplayInstanceManager.NO_TINT, DisplayInstanceManager.NO_TINT);
		boolean instanced = known != DisplayInstanceManager.KNOWN_UNBUILT
				? known == DisplayInstanceManager.KNOWN_INSTANCED
				: DisplayInstancing.manager().submit(
				key,
				(captureStack, buffers) -> {
					CapturingBufferSource capture = new CapturingBufferSource(buffers);
					dro$capturing = true;
					try {
						self.render(stack, context, leftHand, captureStack, capture, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY, model);
					} finally {
						dro$capturing = false;
					}
					return true;
				},
				poseStack.last(),
				light,
				overlay,
				DisplayInstanceManager.NO_TINT);

		if (instanced) {
			DroStats.itemEntityInstanced();
			ci.cancel();
		}
	}
}
*///?}
