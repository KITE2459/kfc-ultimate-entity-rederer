package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 {

import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Display.class)
public abstract class DisplayStaticTickMixin {
	@Inject(method = "tick()V", at = @At("TAIL"), require = 0)
	private void dro$tickDone(CallbackInfo ci) {
		((DroStaticHolder) (Object) this).dro$tickDone();
	}
}
//?}
