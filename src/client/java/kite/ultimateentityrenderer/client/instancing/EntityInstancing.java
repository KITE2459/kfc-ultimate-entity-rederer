package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.PoseStack;

/**
 * The checks every entity hook makes before handing something to the manager, in one place: is
 * instancing running, is this kind switched on, and is the thing outlined (the outline is a separate
 * feature pass our draw does not take part in).
 */
public final class EntityInstancing {
	private EntityInstancing() {
	}

	/**
	 * @param what    names the kind in the F3 reasons
	 * @param enabled the config switch for this kind; off is a silent hand-back to vanilla
	 * @return true when the call was instanced and the caller must cancel the vanilla one
	 */
	public static boolean submit(
			String what,
			boolean enabled,
			DisplayMeshKey key,
			DisplayMeshCache.Capture capture,
			PoseStack.Pose pose,
			int light,
			int overlay,
			int outlineColor) {
		if (!allowed(what, enabled, outlineColor)) return false;
		return DisplayInstancing.manager().submit(key, capture, pose, light, overlay, DisplayInstanceManager.NO_TINT);
	}

	/**
	 * The fast path for a mesh already decided, so the caller need not build a capture: the same checks
	 * as {@link #submit}, then {@link DisplayInstanceManager#submitKnown}.
	 *
	 * @return one of the manager's {@code KNOWN_} results
	 */
	public static int known(
			String what, boolean enabled, DisplayMeshKey key, PoseStack.Pose pose, int light, int overlay, int outlineColor) {
		if (!allowed(what, enabled, outlineColor)) return DisplayInstanceManager.KNOWN_DECLINED;
		return DisplayInstancing.manager().submitKnown(
				key, pose, light, overlay, DisplayInstanceManager.NO_TINT, DisplayInstanceManager.NO_TINT);
	}

	/** The checks alone, for a caller that submits more than one mesh and so cannot use {@link #submit}. */
	public static boolean allowed(String what, boolean enabled, int outlineColor) {
		DisplayInstanceManager manager = DisplayInstancing.manager();

		if (!DisplayInstancing.isActive()) {
			manager.cache().countSkip(what + ": instancing inactive");
			return false;
		}
		if (!enabled) return false;
		if (outlineColor != 0) {
			manager.cache().countSkip(what + ": glowing");
			return false;
		}
		return true;
	}
}
//?}
