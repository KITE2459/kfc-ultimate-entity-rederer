package kite.ultimateentityrenderer.client.duck;

/**
 * Per-display scratch state for frustum culling, mixed into {@code DisplayEntity}.
 * <p>
 * The radius is allowed to grow instantly but only shrinks gradually, so a display that is
 * interpolating from a large scale down to a small one keeps a bounding box big enough to cover the
 * whole animation instead of popping out of view halfway through.
 */
public interface DroCullRadiusHolder {
	float dro$getCullRadius();

	void dro$setCullRadius(float radius);

	long dro$getCullRadiusTime();

	void dro$setCullRadiusTime(long time);

	/**
	 * Local-space radius measured from this display's captured geometry, or 0 if unknown.
	 *
	 * <p>Beats the configured per-type guess: a custom item model can reach far past the assumed
	 * half block, and a box sized from the guess culls it while it is still on screen.
	 */
	float dro$getMeasuredRadius();

	void dro$setMeasuredRadius(float radius);

	/**
	 * The box last computed for this display. Its radius comes from tracked data and the measured geometry, both of
	 * which drop the memo when they change, so a display that only moves reuses the radius.
	 */
	record BoxMemo(net.minecraft.world.phys.AABB box, long tick, double x, double y, double z, double radius) {
	}

	BoxMemo dro$getBoxMemo();

	void dro$setBoxMemo(BoxMemo memo);
}
