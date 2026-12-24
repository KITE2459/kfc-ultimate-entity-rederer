package kite.ultimateentityrenderer.client.cull;

import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.duck.DroCullRadiusHolder;
import kite.ultimateentityrenderer.client.mixin.DisplayEntityDataAccessor;
import kite.ultimateentityrenderer.client.mixin.TextDisplayLineWidthAccessor;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3fc;

/**
 * Builds a usable bounding box for display entities that never got an explicit width/height.
 *
 * <p>Why this exists: the display renderer says a display can be culled only when it has a size, which
 * it does not by default (width and height 0). "Cannot be culled" means "always render", so a display
 * left at the default size is handed to the renderer every frame even when it sits behind the camera.
 * Building a conservative box lets the normal frustum test do its job.
 *
 * <p>The box is a cube around the entity's origin whose half-extent is
 * {@code |translation| + baseRadius * maxScale + margin}. Using a rotation-invariant radius means we
 * never have to reason about the left/right rotations or billboard modes, and we can never cull
 * something that is actually on screen.
 *
 * <p>The class is written twice, once per naming era: Mojang names from 26.1, Yarn names before. The
 * logic is the same line for line; keep the two in step.
 */
public final class DisplayCulling {
	private DisplayCulling() {
	}

	/**
	 * Resolved once. Reading the tracked vectors directly avoids building (and lazily decomposing)
	 * a transformation for every display on every frame. If the accessor mixin ever fails to apply
	 * the radius falls back to "effectively always visible" instead of crashing.
	 */
	/** How long a radius is reused when nothing announced a change. */
	private static final long BOX_TICKS = 10L;

	private static final EntityDataAccessor<Vector3fc> TRANSLATION;
	private static final EntityDataAccessor<Vector3fc> SCALE;

	static {
		EntityDataAccessor<Vector3fc> translation = null;
		EntityDataAccessor<Vector3fc> scale = null;
		try {
			translation = DisplayEntityDataAccessor.dro$translation();
			scale = DisplayEntityDataAccessor.dro$scale();
		} catch (Throwable ignored) {
			// Accessor not applied - handled by the fallback in targetRadius.
		}
		TRANSLATION = translation;
		SCALE = scale;
	}

	/**
	 * @return true when this display has no meaningful vanilla visibility box and we should supply
	 * one instead.
	 */
	public static boolean shouldOverride(Display entity) {
		if (!DroConfig.get().cullingActive()) return false;
		// Respect an explicitly configured width/height - the pack author tuned it on purpose.
		DisplayEntityDataAccessor size = (DisplayEntityDataAccessor) entity;
		return size.dro$width() == 0.0F || size.dro$height() == 0.0F;
	}

	public static AABB computeBox(Display entity) {
		double x = entity.getX();
		double y = entity.getY();
		double z = entity.getZ();
		long now = entity.level() == null ? 0L : entity.level().getGameTime();

		DroCullRadiusHolder holder = entity instanceof DroCullRadiusHolder h ? h : null;
		if (holder != null) {
			DroCullRadiusHolder.BoxMemo memo = holder.dro$getBoxMemo();
			// Redone now and then all the same, for the slow shrink of the radius.
			if (memo != null && now - memo.tick() >= 0L && now - memo.tick() < BOX_TICKS) {
				if (memo.x() == x && memo.y() == y && memo.z() == z) return memo.box();
				return store(holder, memo.radius(), memo.tick(), x, y, z);
			}
		}

		DroConfig.Culling cfg = DroConfig.get().culling;
		double radius = stickyRadius(entity, cfg, now) + cfg.margin;
		return store(holder, radius, now, x, y, z);
	}

	private static AABB store(DroCullRadiusHolder holder, double radius, long tick, double x, double y, double z) {
		AABB box = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
		if (holder != null) holder.dro$setBoxMemo(new DroCullRadiusHolder.BoxMemo(box, tick, x, y, z, radius));
		return box;
	}

	private static float targetRadius(Display entity, DroConfig.Culling cfg) {
		float base = baseRadius(entity, cfg);

		// Prefer what the geometry actually measured over the configured guess for its type.
		if (entity instanceof DroCullRadiusHolder holder) {
			base = Math.max(base, holder.dro$getMeasuredRadius());
		}

		// Accessors missing: no cheap path, so size by the maximum plausible reach instead.
		if (TRANSLATION == null || SCALE == null) return 512.0F;

		return radiusFrom(entity.getEntityData().get(TRANSLATION), entity.getEntityData().get(SCALE), base);
	}

	private static float baseRadius(Display entity, DroConfig.Culling cfg) {
		if (entity instanceof Display.BlockDisplay) return cfg.blockBaseRadius;
		if (entity instanceof Display.ItemDisplay) return cfg.itemBaseRadius;

		if (entity instanceof Display.TextDisplay text) {
			// Text is drawn at a 0.025 scale and centred, so half of the configured line width in
			// pixels is the horizontal reach; the +1 covers line height and the background quad.
			float fromLineWidth = ((TextDisplayLineWidthAccessor) text).dro$lineWidth() * 0.0125F + 1.0F;
			return Math.max(cfg.textBaseRadius, fromLineWidth);
		}

		return cfg.textBaseRadius;
	}

	private static float stickyRadius(Display entity, DroConfig.Culling cfg, long now) {
		float target = targetRadius(entity, cfg);
		return entity instanceof DroCullRadiusHolder holder ? sticky(holder, target, cfg, now) : target;
	}

	// ------------------------------------------------------------------ the same on every version

	private static float radiusFrom(Vector3fc translation, Vector3fc scale, float base) {
		float maxScale = Math.max(Math.abs(scale.x()), Math.max(Math.abs(scale.y()), Math.abs(scale.z())));
		float offset = translation.length();

		float radius = offset + base * maxScale;
		if (!Float.isFinite(radius)) {
			// A NaN/infinite transform would produce a NaN box; vanilla falls back to a small cube
			// in that case, so give it something large enough to be effectively "always visible".
			return 512.0F;
		}
		return radius;
	}

	/** Grows at once, shrinks slowly: a display that was large for a moment keeps the larger box briefly. */
	private static float sticky(DroCullRadiusHolder holder, float target, DroConfig.Culling cfg, long now) {
		float current = holder.dro$getCullRadius();

		if (target >= current) {
			holder.dro$setCullRadius(target);
			holder.dro$setCullRadiusTime(now);
			return target;
		}

		long elapsed = now - holder.dro$getCullRadiusTime();
		if (elapsed <= 0L) {
			return current;
		}

		float shrink = cfg.radiusShrinkPerTick;
		if (shrink <= 0.0F) {
			return current;
		}

		// Exponential decay towards the target, capped so it always converges.
		float factor = (float) Math.pow(1.0F - shrink, Math.min(elapsed, 200L));
		float decayed = Math.max(target, current * factor);

		holder.dro$setCullRadius(decayed);
		holder.dro$setCullRadiusTime(now);
		return decayed;
	}
}
