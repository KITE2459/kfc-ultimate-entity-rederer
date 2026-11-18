package kite.ultimateentityrenderer.client.mixin;

import kite.ultimateentityrenderer.client.duck.DroCullRadiusHolder;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Adds the sticky culling radius storage to every display entity. */
@Mixin(Display.class)
public abstract class DisplayEntityMixin implements DroCullRadiusHolder {
	@Unique
	private float dro$cullRadius;

	@Unique
	private long dro$cullRadiusTime = Long.MIN_VALUE;

	@Override
	public float dro$getCullRadius() {
		return dro$cullRadius;
	}

	@Override
	public void dro$setCullRadius(float radius) {
		this.dro$cullRadius = radius;
	}

	@Unique
	private float dro$measuredRadius;

	@Override
	public float dro$getMeasuredRadius() {
		return dro$measuredRadius;
	}

	@Override
	public void dro$setMeasuredRadius(float radius) {
		// Only ever grows: a display can swap to a smaller model, but shrinking the box in step
		// would risk culling it during the frame the swap lands.
		if (radius > dro$measuredRadius) dro$measuredRadius = radius;
	}

	@Unique
	private BoxMemo dro$boxMemo;

	@Override
	public BoxMemo dro$getBoxMemo() {
		return dro$boxMemo;
	}

	@Override
	public void dro$setBoxMemo(BoxMemo memo) {
		this.dro$boxMemo = memo;
	}

	@Override
	public long dro$getCullRadiusTime() {
		return dro$cullRadiusTime;
	}

	@Override
	public void dro$setCullRadiusTime(long time) {
		this.dro$cullRadiusTime = time;
	}
}
