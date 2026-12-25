package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 {

import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A display that has not changed for a while is not ticked: there is nothing for the tick to do. */
@Mixin(ClientLevel.class)
public abstract class IdleDisplayTickMixin {
	@Inject(method = "tickNonPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void dro$skipIdle(Entity entity, CallbackInfo ci) {
		if (entity instanceof Display && ((DroStaticHolder) entity).dro$idle() && !entity.isVehicle()
				&& DroConfig.get().instancing.staticDisplays) {
			ci.cancel();
		}
	}
}
//?}
