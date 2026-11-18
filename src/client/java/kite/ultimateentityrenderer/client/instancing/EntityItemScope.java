package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.4 {
/*// 1.21 to 1.21.3 have no per-entity item render state: every item goes through ItemRenderer.render, hands and
// menus included. The renderers of dropped items, thrown items and item frames open this scope around their
// own render, and only inside it is an ItemRenderer.render call instanced.
//
// ponytail: a render that throws leaves the scope open until the next frame starts (reset below), so an item
// drawn in a hand in between could be instanced; it is keyed by stack and context, so it would still look right.
public final class EntityItemScope {
	private static int depth;

	private EntityItemScope() {
	}

	public static void enter() {
		depth++;
	}

	public static void exit() {
		if (depth > 0) depth--;
	}

	public static boolean active() {
		return depth > 0;
	}

	public static void reset() {
		depth = 0;
	}
}
*///?}
