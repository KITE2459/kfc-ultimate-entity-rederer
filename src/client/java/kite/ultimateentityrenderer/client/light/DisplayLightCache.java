package kite.ultimateentityrenderer.client.light;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;

/**
 * Per-tick memo for the world light lookups done once per display, per frame.
 * <p>
 * A vehicle built out of a couple of hundred displays resolves to only a handful of distinct block
 * positions, so nearly every lookup after the first is a hit. Entries live for a single tick, which
 * keeps lighting visually identical to vanilla while collapsing the repeated chunk lookups.
 * <p>
 * Render-thread only - no synchronisation needed, and none wanted on this path.
 * <p>
 * The entity-facing half is written twice, once per naming era (Mojang names from 26.1, Yarn before);
 * the cache itself is shared.
 */
public final class DisplayLightCache {
	private static final int MISSING = Integer.MIN_VALUE;

	private static final Long2IntOpenHashMap BLOCK_LIGHT = newMap();
	private static final Long2IntOpenHashMap SKY_LIGHT = newMap();

	private static long currentTick = Long.MIN_VALUE;

	private DisplayLightCache() {
	}

	private static Long2IntOpenHashMap newMap() {
		Long2IntOpenHashMap map = new Long2IntOpenHashMap(256);
		map.defaultReturnValue(MISSING);
		return map;
	}

	/**
	 * True when this display must not use the cache, so the caller can bail immediately.
	 *
	 * <p>Named for what it returns. A brightness override means vanilla never touches the world at
	 * all and the value does not depend on position, so there is nothing to memoise.
	 */
	public static boolean shouldBypass(Display entity) {
		if (!DroConfig.get().lightCacheActive()) return true;
		if (entity.level() == null) return true;

		Display.RenderState state = entity.renderState();
		return state != null && state.brightnessOverride() != -1;
	}

	public static int getBlockLight(Display entity, BlockPos pos) {
		return get(BLOCK_LIGHT, entity.level().getGameTime(), pos.asLong());
	}

	public static int getSkyLight(Display entity, BlockPos pos) {
		return get(SKY_LIGHT, entity.level().getGameTime(), pos.asLong());
	}

	public static void putBlockLight(Display entity, BlockPos pos, int value) {
		put(BLOCK_LIGHT, entity.level().getGameTime(), pos.asLong(), value);
	}

	public static void putSkyLight(Display entity, BlockPos pos, int value) {
		put(SKY_LIGHT, entity.level().getGameTime(), pos.asLong(), value);
	}

	// ------------------------------------------------------------------ the same on every version

	private static int get(Long2IntOpenHashMap map, long tick, long pos) {
		rollTickIfNeeded(tick);
		int value = map.get(pos);

		if (value == MISSING) {
			DroStats.lightCacheMiss();
		} else {
			DroStats.lightCacheHit();
		}
		return value;
	}

	private static void put(Long2IntOpenHashMap map, long tick, long pos, int value) {
		rollTickIfNeeded(tick);

		if (map.size() >= DroConfig.get().light.cacheEntries) {
			map.clear();
		}
		map.put(pos, value);
	}

	/** True when the lookup found something, i.e. the sentinel was not returned. */
	public static boolean isCached(int value) {
		return value != MISSING;
	}

	private static void rollTickIfNeeded(long tick) {
		if (tick != currentTick) {
			currentTick = tick;
			BLOCK_LIGHT.clear();
			SKY_LIGHT.clear();
		}
	}

	public static void clear() {
		BLOCK_LIGHT.clear();
		SKY_LIGHT.clear();
		currentTick = Long.MIN_VALUE;
	}
}
