package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 {

import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
//? if >=26.2 {
import kite.ultimateentityrenderer.client.instancing.ParkedDisplays;
//?}
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.network.syncher.EntityDataAccessor;
//? if >=26.1 {
import net.minecraft.world.entity.Display;
//?}
import net.minecraft.world.entity.Entity;
//? if >=26.3 {
import net.minecraft.world.entity.PositionPath;
//?} else if >=26.1 {
/*import net.minecraft.world.phys.Vec3;
import java.util.Optional;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps what {@link StaticDisplays} recorded for a display on the display itself, and drops it the moment
 * anything it was recorded from may have changed: tracked data (and, once the display's own tick has applied
 * it, the render state that data feeds), rotation, removal. A move keeps it: the record is drawn where the entity is.
 */
@Mixin(Entity.class)
public abstract class EntityStaticMixin implements DroStaticHolder {
	@Unique
	private StaticDisplays.Entry dro$entry;

	/** Data changed since the display last ticked; its render state is replaced by that tick, not by the update. */
	@Unique
	private boolean dro$dataPending;

	/** Ticks since the display last changed, moved or interpolated. */
	@Unique
	private int dro$quiet;


	@Unique
	private double dro$range = -1.0;

	/** Longer than any step an update or a teleport starts before its first tick is seen as interpolating. */
	@Unique
	private static final int QUIET_TICKS = 40;

	@Override
	public boolean dro$idle() {
		return dro$quiet >= QUIET_TICKS;
	}

	@Override
	public double dro$rangeSquared() {
		if (dro$range < 0.0) {
			double range = ((DisplayViewRangeAccessor) this).dro$viewRange() * 64.0;
			dro$range = range * range;
		}
		return dro$range;
	}

	@Override
	public StaticDisplays.Entry dro$staticEntry() {
		return dro$entry;
	}

	@Override
	public void dro$staticEntry(StaticDisplays.Entry entry) {
		if (entry == null) dro$drop();
		else this.dro$entry = entry;
	}

	@Override
	public void dro$tickDone() {
		if (dro$dataPending) {
			dro$dataPending = false;
			dro$drop();
		}
		//? if >=26.1 {
		Display display = (Display) (Object) this;
		if (display.isInterpolating() || display.calculateInterpolationProgress(1.0F) < 1.0F) dro$quiet = 0;
		else dro$quiet++;
		//?}
	}

	//? if >=26.2 {
	@Unique
	private ParkedDisplays.Dormant dro$dormant;

	@Override
	public ParkedDisplays.Dormant dro$dormant() {
		return dro$dormant;
	}

	@Override
	public void dro$dormant(ParkedDisplays.Dormant dormant) {
		this.dro$dormant = dormant;
	}

	@Override
	public void dro$disturbed() {
		dro$quiet = 0;
		dro$rouse();
	}

	@Override
	public float dro$viewRange() {
		return (float) (Math.sqrt(dro$rangeSquared()) / 64.0);
	}

	/** Back into vanilla's loop and tick list; what was recorded stays. */
	@Unique
	private void dro$rouse() {
		if (dro$dormant != null) ParkedDisplays.wake((Entity) (Object) this);
		if (dro$entry != null) dro$unpark();
	}

	/** A display that gains or loses a passenger, or a vehicle, is ticked and followed again. */
	@Inject(method = "addPassenger(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), require = 0)
	private void dro$carries(Entity passenger, CallbackInfo ci) {
		dro$quiet = 0;
		dro$rouse();
		if (passenger instanceof Display) ((DroStaticHolder) passenger).dro$disturbed();
	}
	//?}

	@Unique
	private void dro$drop() {
		//? if >=26.2 {
		if (dro$entry != null) dro$unpark();
		//?}
		dro$entry = null;
	}

	//? if >=26.2 {
	@Unique
	private void dro$unpark() {
		if (dro$entry.parked()) ParkedDisplays.unpark(dro$entry);
	}
	//?}

	@Inject(method = "onSyncedDataUpdated(Lnet/minecraft/network/syncher/EntityDataAccessor;)V", at = @At("HEAD"), require = 0)
	private void dro$dataChanged(EntityDataAccessor<?> accessor, CallbackInfo ci) {
		//? if >=26.2 {
		dro$rouse();
		//?}
		dro$drop();
		dro$dataPending = true;
		dro$quiet = 0;
		dro$range = -1.0;
	}

	//? if >=26.1 {
	@Inject(method = "setPosRaw(DDD)V", at = @At("HEAD"), require = 0)
	private void dro$moved(double x, double y, double z, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (x == self.getX() && y == self.getY() && z == self.getZ()) return;
		dro$quiet = 0;
		//? if >=26.2 {
		// Back into the loop, which draws the record wherever the display now is.
		dro$rouse();
		//?}
	}

	/** The server repeats every entity's position every three seconds; for one that stands there already that is nothing. */
	//? if >=26.3 {
	@Inject(method = "moveOrInterpolateTo(Lnet/minecraft/world/entity/PositionPath;FFZ)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void dro$sameSpot(PositionPath path, float yRot, float xRot, boolean turns, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		dro$moveTo((path == null || path.endPosition().equals(self.position()))
				&& (!turns || yRot == self.getYRot() && xRot == self.getXRot()), ci);
	}
	//?} else {
	/*@Inject(method = "moveOrInterpolateTo(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V", at = @At("HEAD"), cancellable = true, require = 0)
	private void dro$sameSpot(Optional<Vec3> pos, Optional<Float> yRot, Optional<Float> xRot, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		dro$moveTo((pos.isEmpty() || pos.get().equals(self.position()))
				&& (yRot.isEmpty() || yRot.get() == self.getYRot()) && (xRot.isEmpty() || xRot.get() == self.getXRot()), ci);
	}
	*///?}

	@Unique
	private void dro$moveTo(boolean already, CallbackInfo ci) {
		if (already) {
			// Not ticked, or about to stop being: cancelled, so that nothing has to be woken for it.
			if (dro$quiet >= QUIET_TICKS) ci.cancel();
			return;
		}
		dro$quiet = 0;
		//? if >=26.2 {
		// The interpolation this starts advances in the tick, so the display has to be ticked again.
		dro$rouse();
		//?}
	}
	//?}

	@Inject(method = "setYRot(F)V", at = @At("HEAD"), require = 0)
	private void dro$turned(float yRot, CallbackInfo ci) {
		if (dro$entry != null && yRot != ((Entity) (Object) this).getYRot()) dro$drop();
	}

	@Inject(method = "setXRot(F)V", at = @At("HEAD"), require = 0)
	private void dro$tilted(float xRot, CallbackInfo ci) {
		if (dro$entry != null && xRot != ((Entity) (Object) this).getXRot()) dro$drop();
	}

	@Inject(method = "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;)V", at = @At("HEAD"), require = 0)
	private void dro$removed(Entity.RemovalReason reason, CallbackInfo ci) {
		dro$drop();
	}
}
//?}
