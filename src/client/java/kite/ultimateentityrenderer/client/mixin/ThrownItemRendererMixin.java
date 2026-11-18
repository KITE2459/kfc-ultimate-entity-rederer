package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import kite.ultimateentityrenderer.client.instancing.ItemEntityKeys;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.entity.state.ThrownItemRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Snowballs, eggs, pearls, potions: the item is billboarded by the renderer, which is just its pose. */
@Mixin(ThrownItemRenderer.class)
public abstract class ThrownItemRendererMixin {

	// The renderer is generic over "Entity & ItemSupplier", so the erased parameter is Entity.
	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/ThrownItemRenderState;F)V",
			at = @At("RETURN"))
	private void dro$recordKey(Entity entity, ThrownItemRenderState state, float partialTicks, CallbackInfo ci) {
		ItemEntityKeys.tag(state.item, ((ItemSupplier) entity).getItem(), ItemDisplayContext.GROUND);
	}
}
//?}
