package kite.ultimateentityrenderer.client;

/**
 * Very cheap frame counters, used only for the optional F3 lines. Plain ints on the render thread -
 * exact accuracy is not important here and atomics would show up on the hot path.
 */
public final class DroStats {
	private DroStats() {
	}

	// Accumulated during the current frame.
	private static int blockDisplaysRendered;
	private static int itemDisplaysRendered;
	private static int textDisplaysRendered;
	private static int lightCacheHits;
	private static int lightCacheMisses;

	// Snapshot of the previous frame, which is what the HUD reads.
	private static int lastBlockDisplaysRendered;
	private static int lastItemDisplaysRendered;
	private static int lastTextDisplaysRendered;
	private static int lastLightCacheHits;
	private static int lastLightCacheMisses;

	/**
	 * Every display of this type handed to the renderer this frame, whichever path then took it.
	 *
	 * <p>Counted at the top of the render call rather than inside one path or the other. The item
	 * counter used to sit in the render-state rebuild, which runs for every item display regardless
	 * of instancing, while the block one sat in a call the instanced path cancels - so the two lines
	 * were measuring different things and item read the same number twice.
	 */
	public static void blockDisplayRendered() {
		blockDisplaysRendered++;
	}

	public static void itemDisplayRendered() {
		itemDisplaysRendered++;
	}

	public static void textDisplayRendered() {
		textDisplaysRendered++;
	}

	public static void lightCacheHit() {
		lightCacheHits++;
	}

	public static void lightCacheMiss() {
		lightCacheMisses++;
	}

	private static int blockDisplaysInstanced;
	private static int itemDisplaysInstanced;
	private static int lastBlockDisplaysInstanced;
	private static int lastItemDisplaysInstanced;

	public static void blockDisplayInstanced() {
		blockDisplaysInstanced++;
	}

	public static void itemDisplayInstanced() {
		itemDisplaysInstanced++;
	}

	private static int textDisplaysInstanced;
	private static int lastTextDisplaysInstanced;

	public static void textDisplayInstanced() {
		textDisplaysInstanced++;
	}

	public static String instancingLine() {
		return String.format(
				"[UER] of which instanced: block %d, item %d, text %d",
				lastBlockDisplaysInstanced, lastItemDisplaysInstanced, lastTextDisplaysInstanced);
	}

	// Dropped items, counted per copy drawn (a stack draws one to five) rather than per entity.
	private static int itemEntitiesRendered;
	private static int itemEntitiesInstanced;
	private static int lastItemEntitiesRendered;
	private static int lastItemEntitiesInstanced;

	public static void itemEntityRendered() {
		itemEntitiesRendered++;
	}

	public static void itemEntityInstanced() {
		itemEntitiesInstanced++;
	}

	public static String entityLine() {
		return String.format(
				"[UER] item entities: %d, of which instanced %d", lastItemEntitiesRendered, lastItemEntitiesInstanced);
	}

	// Item frames' frames and paintings.
	private static int placedEntitiesRendered;
	private static int placedEntitiesInstanced;
	private static int lastPlacedEntitiesRendered;
	private static int lastPlacedEntitiesInstanced;

	public static void placedEntityRendered() {
		placedEntitiesRendered++;
	}

	public static void placedEntityInstanced() {
		placedEntitiesInstanced++;
	}

	// Entity models, counted per model submitted (an entity submits several: body, armour, cape).
	private static int entityModelsRendered;
	private static int entityModelsInstanced;
	private static int lastEntityModelsRendered;
	private static int lastEntityModelsInstanced;

	public static void entityModelRendered() {
		entityModelsRendered++;
	}

	public static void entityModelInstanced() {
		entityModelsInstanced++;
	}

	public static String entityModelLine() {
		return String.format(
				"[UER] entity models: %d, of which instanced %d", lastEntityModelsRendered, lastEntityModelsInstanced);
	}

	/** Says outright what the setting is, so the F3 reasons about Fabric meshes cannot be misread. */
	public static String meshSettingLine() {
		return "[UER] fabricMeshes setting: "
				+ (DroConfig.get().instancing.fabricMeshes ? "ON (instanced)" : "OFF (drawn by vanilla)");
	}

	private static int staticReused;
	private static int staticRedone;

	/** Written by the static displays once per frame: drawn from a kept record, and sent through vanilla again. */
	private static String staticRefusals = "";

	public static void staticDisplays(int reused, int redone, String refusals) {
		staticRefusals = refusals;
		staticReused = reused;
		staticRedone = redone;
	}

	public static String staticLine() {
		return String.format("[UER] static displays: %d from kept records, %d redone", staticReused, staticRedone)
				+ (staticRefusals.isEmpty() ? "" : " | cannot keep:" + staticRefusals);
	}

	public static String placedLine() {
		return String.format(
				"[UER] frames/paintings: %d, of which instanced %d", lastPlacedEntitiesRendered, lastPlacedEntitiesInstanced);
	}

	private static long tick;

	/**
	 * Monotonic client tick counter. Used to do per-tick work (such as re-signalling animated
	 * sprites) without reaching for {@code MinecraftClient} on the hot path. Advanced by
	 * {@link #rollTick()}, which is separate from the per-frame counter roll.
	 */
	public static long tick() {
		return tick;
	}

	/** Called once per client tick. Only advances the tick clock; the counters roll per frame. */
	public static void rollTick() {
		tick++;
	}

	/**
	 * Called once per rendered frame; rolls the live counters into the reported snapshot.
	 *
	 * <p>Per frame, not per tick. The counters increment once per display per frame, so snapshotting
	 * them per tick reported the number of displays multiplied by the frame rate divided by twenty -
	 * a figure that moved when the frame rate moved and had to be divided in your head before it
	 * meant anything. Rolling here makes the reported number the count actually on screen.
	 */
	public static void rollFrame() {
		lastBlockDisplaysRendered = blockDisplaysRendered;
		lastItemDisplaysRendered = itemDisplaysRendered;
		lastTextDisplaysRendered = textDisplaysRendered;
		lastLightCacheHits = lightCacheHits;
		lastLightCacheMisses = lightCacheMisses;
		lastBlockDisplaysInstanced = blockDisplaysInstanced;
		lastItemDisplaysInstanced = itemDisplaysInstanced;
		lastTextDisplaysInstanced = textDisplaysInstanced;
		lastItemEntitiesRendered = itemEntitiesRendered;
		lastItemEntitiesInstanced = itemEntitiesInstanced;

		lastEntityModelsRendered = entityModelsRendered;
		lastEntityModelsInstanced = entityModelsInstanced;
		entityModelsRendered = 0;
		entityModelsInstanced = 0;
		lastPlacedEntitiesRendered = placedEntitiesRendered;
		lastPlacedEntitiesInstanced = placedEntitiesInstanced;

		placedEntitiesRendered = 0;
		placedEntitiesInstanced = 0;
		itemEntitiesRendered = 0;
		itemEntitiesInstanced = 0;
		blockDisplaysInstanced = 0;
		itemDisplaysInstanced = 0;
		textDisplaysInstanced = 0;
		blockDisplaysRendered = 0;
		itemDisplaysRendered = 0;
		textDisplaysRendered = 0;
		lightCacheHits = 0;
		lightCacheMisses = 0;
	}

	public static String summaryLine() {
		return String.format(
				"[UER] displays: block %d, item %d, text %d",
				lastBlockDisplaysRendered,
				lastItemDisplaysRendered,
				lastTextDisplaysRendered);
	}

	/** The F3 block: a debug screen entry on 1.21.9+, appended to the left column before that. */
	public static java.util.List<String> debugLines() {
		java.util.List<String> lines = new java.util.ArrayList<>();
		lines.add(summaryLine());
		lines.add(instancingLine() + " | " + kite.ultimateentityrenderer.client.instancing.DisplayInstancing.statusText());
		lines.add(entityLine());
		lines.add(placedLine());
		if (DroConfig.get().instancing.staticDisplays) lines.add(staticLine());
		lines.add(entityModelLine());
		lines.add(meshSettingLine());
		lines.addAll(kite.ultimateentityrenderer.client.instancing.DisplayInstancing.rejectionLines());
		lines.add(drawLine());
		lines.add(meshPoolLine());
		lines.add(lightLine());
		lines.add(String.format(
				"[UER] sodium sprite bridge: %s",
				kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat.canMarkSprites() ? "on"
						: (kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat.needsFallback() ? "MISSING" : "n/a")));
		if (DroConfig.get().debug.profile) lines.add(DroProfiler.line());
		return lines;
	}

	public static String drawLine() {
		var manager = kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager();
		return String.format(
				"[UER] instances submitted %d -> drawn %d in %d calls",
				manager.submittedLastFrame(), manager.drawnLastFrame(), manager.drawCallsLastFrame());
	}

	public static String meshPoolLine() {
		var pool = kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager().meshPool();
		return String.format(
				"[UER] meshes %d (builds %d, wipes %d) | pool %d unique (shared %d)",
				kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager().cache().size(),
				kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager().cache().totalBuilds(),
				kite.ultimateentityrenderer.client.instancing.DisplayInstancing.manager().cache().clears(),
				pool.size(),
				pool.reused());
	}

	public static String lightLine() {
		return "[UER] light cache hit: " + ratio(lastLightCacheHits, lastLightCacheMisses);
	}

	private static String ratio(int hits, int misses) {
		int total = hits + misses;
		if (total == 0) return "-";
		return (hits * 100 / total) + "%";
	}
}
