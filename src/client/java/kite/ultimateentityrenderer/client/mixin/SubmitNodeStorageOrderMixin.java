package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import kite.ultimateentityrenderer.client.duck.DroOrderedSubmits;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Writes each collection's order on it as it is handed out. See {@link DroOrderedSubmits}. */
@Mixin(SubmitNodeStorage.class)
public abstract class SubmitNodeStorageOrderMixin {
	@Inject(method = "order(I)Lnet/minecraft/client/renderer/SubmitNodeCollection;", at = @At("RETURN"))
	private void dro$noteOrder(int order, CallbackInfoReturnable<SubmitNodeCollection> cir) {
		((DroOrderedSubmits) cir.getReturnValue()).dro$setOrder(order);
	}
}
//?}
