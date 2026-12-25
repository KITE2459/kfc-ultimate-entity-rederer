package kite.ultimateentityrenderer.client.mixin;

//? if >=26.2 {

import kite.ultimateentityrenderer.client.instancing.ParkedDisplays;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the list of entities vanilla's loop still walks while some displays are parked. */
@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$EntityCallbacks")
public abstract class ParkedEntityCallbacksMixin {
	@Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"), require = 0)
	private void dro$added(Entity entity, CallbackInfo ci) {
		ParkedDisplays.added(entity);
	}

	@Inject(method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), require = 0)
	private void dro$removed(Entity entity, CallbackInfo ci) {
		ParkedDisplays.removed(entity);
	}
}
//?}
