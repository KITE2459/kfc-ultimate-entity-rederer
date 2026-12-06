package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 {

import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps what {@link StaticDisplays} recorded for a display on the display itself, and drops it the moment
 * anything it was recorded from may have changed: tracked data (and, once the display's own tick has applied
 * it, the render state that data feeds), position, rotation, removal.
 */
@Mixin(Entity.class)
public abstract class EntityStaticMixin implements DroStaticHolder {
	@Unique
	private StaticDisplays.Entry dro$entry;

	/** Data changed since the display last ticked; its render state is replaced by that tick, not by the update. */
	@Unique
	private boolean dro$dataPending;

	@Override
	public StaticDisplays.Entry dro$staticEntry() {
		return dro$entry;
	}

	@Override
	public void dro$staticEntry(StaticDisplays.Entry entry) {
		this.dro$entry = entry;
	}

	@Override
	public void dro$tickDone() {
		if (dro$dataPending) {
			dro$dataPending = false;
			dro$entry = null;
		}
	}

	@Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("HEAD"), require = 0)
	private void dro$dataChanged(EntityDataAccessor<?> accessor, CallbackInfo ci) {
		dro$entry = null;
		dro$dataPending = true;
	}

	@Inject(method = "setPosRaw(DDD)V", at = @At("HEAD"), require = 0)
	private void dro$moved(double x, double y, double z, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (dro$entry != null && (x != self.getX() || y != self.getY() || z != self.getZ())) dro$entry = null;
	}

	@Inject(method = "setYRot(F)V", at = @At("HEAD"), require = 0)
	private void dro$turned(float yRot, CallbackInfo ci) {
		if (dro$entry != null && yRot != ((Entity) (Object) this).getYRot()) dro$entry = null;
	}

	@Inject(method = "setXRot(F)V", at = @At("HEAD"), require = 0)
	private void dro$tilted(float xRot, CallbackInfo ci) {
		if (dro$entry != null && xRot != ((Entity) (Object) this).getXRot()) dro$entry = null;
	}

	@Inject(method = "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("HEAD"), require = 0)
	private void dro$removed(Entity.RemovalReason reason, CallbackInfo ci) {
		dro$entry = null;
	}
}
//?}
