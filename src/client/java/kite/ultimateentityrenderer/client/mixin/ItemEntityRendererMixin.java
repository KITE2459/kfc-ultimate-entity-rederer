package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import kite.ultimateentityrenderer.client.instancing.ItemEntityKeys;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dropped items: tags the render state with its mesh key; see {@link ItemEntityKeys}. */
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityRendererMixin {

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",
			at = @At("RETURN"))
	private void dro$recordKey(ItemEntity entity, ItemEntityRenderState state, float partialTicks, CallbackInfo ci) {
		ItemEntityKeys.tag(state.item, entity.getItem(), ItemDisplayContext.GROUND);
	}
}
//?}
