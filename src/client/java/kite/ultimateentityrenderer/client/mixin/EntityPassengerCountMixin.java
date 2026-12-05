package kite.ultimateentityrenderer.client.mixin;

import kite.ultimateentityrenderer.client.DroConfig;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every entity is asked each frame (and tick) how many players ride it, to see whether a frozen tick
 * rate applies. Vanilla answers by streaming the whole passenger tree even when there is none, which was
 * 8% of the render thread with 5000 displays.
 */
@Mixin(Entity.class)
public abstract class EntityPassengerCountMixin {

	@Inject(method = "countPlayerPassengers()I", at = @At("HEAD"), cancellable = true, require = 0)
	private void dro$noPassengers(CallbackInfoReturnable<Integer> cir) {
		if (DroConfig.get().enabled && ((Entity) (Object) this).getPassengers().isEmpty()) cir.setReturnValue(0);
	}
}
