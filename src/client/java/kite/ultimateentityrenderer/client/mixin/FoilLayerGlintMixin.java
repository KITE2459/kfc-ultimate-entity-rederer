package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the models an enchanted item submits vanilla-drawn: a shield's or trident's glint is a pass of its own
 * over them (on 26.3 a patterned shield's), and it needs the depth vanilla's own draw left.
 */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class FoilLayerGlintMixin {
	@Shadow
	private ItemStackRenderState.FoilType foilType;

	@Inject(method = "submit", at = @At("HEAD"))
	private void dro$noteGlintPass(CallbackInfo ci) {
		EntityModelInstancing.glintPassFollows = foilType != ItemStackRenderState.FoilType.NONE;
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void dro$done(CallbackInfo ci) {
		EntityModelInstancing.glintPassFollows = false;
	}
}
//?}
