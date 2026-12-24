package kite.ultimateentityrenderer.client.instancing;

//? if >=26.1 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
import kite.ultimateentityrenderer.client.duck.DroStaticState;
import kite.ultimateentityrenderer.client.mixin.DisplayViewRangeAccessor;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Iterator;

/**
 * Displays that stand still are not extracted and submitted again every frame.
 *
 * <p>With a few thousand displays, nearly all of a frame's CPU time went into vanilla's extraction (reading
 * every display's tracked data, interpolating, looking its light up) and submission (building its matrix),
 * only to arrive at the instance record the frame before had already produced. The first time a display is
 * drawn the vanilla way, the records it produced are kept on the entity. While it is unchanged,
 * {@link Filter} keeps the entity away from vanilla's loop and the stored records are written again with
 * only the camera-relative offset recomputed.
 *
 * <p>What lets a record be kept (see {@link #eligible}): the display does not turn (it may move: the record is moved with it), its transformation
 * is not interpolating, it faces a fixed way (a billboard follows the camera), and it has nothing vanilla draws
 * besides the mesh (name tag, shadow, flame, leash, outline). What drops it again: any tracked-data update
 * and, once the display has ticked, the render state that update feeds; any turn or removal (see
 * {@code EntityStaticMixin}); a wiped mesh cache. Light is the one input nothing announces, so a record is
 * redone when it is a tick old, a few hundred a frame so the work spreads out instead of landing all at once.
 */
public final class StaticDisplays {
	private StaticDisplays() {
	}

	/** What one display drew, in the form it can be drawn again from. */
	public static final class Entry {
		long generation;
		long tick;
		Entity entity;
		/** Where the display is drawn: where it was extracted, moved along with the entity since. */
		double x, y, z;
		boolean culled;
		AABB box;
		float viewRange;
		int bx, by, bz;
		int count;
		/** Per instance {@link #FLOATS}: the pose with its translation relative to the entity, then the normal matrix. */
		float[] floats = new float[0];
		/** Per instance {@link #INTS}: light, overlay, tint, background tint. */
		int[] ints = new int[0];
		DisplayMesh[] meshes = new DisplayMesh[0];
	}

	/** Asks whether the section a display is in is compiled and visible; implemented by the level extractor. */
	public interface Sections {
		boolean dro$sectionVisible(int x, int y, int z);
	}

	private static final int FLOATS = 25;
	private static final int INTS = 4;
	/** Light is the one input nothing announces: a record is redone about every half second, and by this age whatever. */
	private static final long MAX_AGE = 20L;
	private static final float REFRESH_TICKS = 10.0F;

	// ------------------------------------------------------------------ the frame

	private static boolean active;
	private static double camX, camY, camZ;
	private static Frustum frustum;
	private static Sections sections;
	private static long now;
	private static float budget;
	private static float partial;
	private static long generation;
	private static int lastReused = 64;

	private static Entry[] pending = new Entry[1024];
	private static int pendingCount;
	private static int refreshed;

	private static final Filter FILTER = new Filter();

	/** Start of the entity loop in vanilla's extraction. */
	public static void beginExtract(
			Vec3 camera, Frustum cullFrustum, Sections sectionCheck, long gameTime, float partialTick, float deltaTicks) {
		java.util.Arrays.fill(pending, 0, pendingCount, null);
		pendingCount = 0;
		refreshed = 0;
		active = DroConfig.get().instancing.staticDisplays && DisplayInstancing.isActive();
		if (!active) return;
		camX = camera.x;
		camY = camera.y;
		camZ = camera.z;
		frustum = cullFrustum;
		sections = sectionCheck;
		now = gameTime;
		generation = DisplayInstancing.manager().cache().generation();
		partial = partialTick;
		// By time passed, not by frame, so a slow frame rate does not redo more of the scene each frame.
		budget = Math.max(16.0F, lastReused * Math.min(deltaTicks, REFRESH_TICKS) / REFRESH_TICKS);
	}

	public static Iterable<Entity> filter(Iterable<Entity> all) {
		if (!active) return all;
		FILTER.base = all;
		return FILTER;
	}

	/** How many displays the extraction left out; the debug screen counts them with the rest. */
	public static int pendingCount() {
		return pendingCount;
	}

	/** After the entities were collected: writes what the filter held back. */
	public static void flush(DisplayInstanceManager manager) {
		int reused = pendingCount;
		if (active && manager.isCollecting()) {
			for (int i = 0; i < reused; i++) manager.emitStatic(pending[i], camX, camY, camZ);
			DroStats.staticDisplays(reused, refreshed, takeRefusals());
		} else {
			// Nothing will draw them this frame; the entities were not extracted either, so they are simply missing.
			pendingCount = 0;
			reused = 0;
		}
		lastReused = reused + refreshed;
		java.util.Arrays.fill(pending, 0, pendingCount, null);
		pendingCount = 0;
	}

	private static final int SKIP = 0;
	private static final int REUSE = 1;
	private static final int REDO = 2;

	/** What vanilla's own visibility test would have said, then whether the record is fresh enough. */
	private static int decide(Entry entry) {
		if (entry.generation != generation || entry.entity.getVehicle() instanceof AbstractMinecart) return REDO;
		// A mesh the cache evicted since is closed.
		for (int i = 0; i < entry.count; i++) if (!entry.meshes[i].isSupported()) return REDO;

		follow(entry);
		double dx = entry.x - camX;
		double dy = entry.y - camY;
		double dz = entry.z - camZ;
		double range = entry.viewRange * 64.0 * Entity.getViewScale();
		if (!(dx * dx + dy * dy + dz * dz < range * range)) return SKIP;
		if (entry.culled && !frustum.isVisible(entry.box)) return SKIP;
		if (!sections.dro$sectionVisible(entry.bx, entry.by, entry.bz)) return SKIP;

		long age = now - entry.tick;
		if (age == 0L) return REUSE;
		if (age > MAX_AGE || budget-- > 0.0F) {
			refreshed++;
			return REDO;
		}
		return REUSE;
	}

	/**
	 * A record is relative to the entity, so a display that only moves (riding something, teleported) is drawn
	 * where it is now, the position extraction would have taken, without being extracted again.
	 */
	private static void follow(Entry entry) {
		Entity entity = entry.entity;
		double x = entity.getX();
		double y = entity.getY();
		double z = entity.getZ();
		if (entity.xOld != x) x = entity.xOld + (x - entity.xOld) * partial;
		if (entity.yOld != y) y = entity.yOld + (y - entity.yOld) * partial;
		if (entity.zOld != z) z = entity.zOld + (z - entity.zOld) * partial;
		if (x == entry.x && y == entry.y && z == entry.z) return;
		if (entry.culled) entry.box = entry.box.move(x - entry.x, y - entry.y, z - entry.z);
		entry.x = x;
		entry.y = y;
		entry.z = z;
		entry.bx = entity.blockPosition().getX();
		entry.by = entity.blockPosition().getY();
		entry.bz = entity.blockPosition().getZ();
	}

	private static final class Filter implements Iterable<Entity>, Iterator<Entity> {
		Iterable<Entity> base;
		private Iterator<Entity> source;
		private Entity next;

		@Override
		public Iterator<Entity> iterator() {
			source = base.iterator();
			next = null;
			return this;
		}

		@Override
		public boolean hasNext() {
			if (next != null) return true;
			while (source.hasNext()) {
				Entity entity = source.next();
				Entry entry = ((DroStaticHolder) entity).dro$staticEntry();
				if (entry != null) {
					int verdict = decide(entry);
					if (verdict == SKIP) continue;
					if (verdict == REUSE) {
						if (pendingCount == pending.length) pending = java.util.Arrays.copyOf(pending, pendingCount * 2);
						pending[pendingCount++] = entry;
						continue;
					}
				}
				next = entity;
				return true;
			}
			return false;
		}

		@Override
		public Entity next() {
			if (next == null && !hasNext()) throw new java.util.NoSuchElementException();
			Entity entity = next;
			next = null;
			return entity;
		}
	}

	// ------------------------------------------------------------------ deciding what may be kept

	/** Whether what is about to be drawn for this display is a pure function of things that announce their changes. */
	public static boolean eligible(Display entity, DisplayEntityRenderState state) {
		if (!active) return false;
		int why = whyNot(entity, state);
		if (why < 0) return true;
		refusedNow[why]++;
		return false;
	}

	private static final String[] REASONS = {
			"interpolating", "facing camera", "glow/name/leash/fire", "shadow", "in a minecart", "turning"};
	private static final int[] refusedNow = new int[REASONS.length];

	private static int whyNot(Display entity, DisplayEntityRenderState state) {
		Display.RenderState render = state.renderState;
		if (render == null || state.interpolationProgress != 1.0F) return 0;
		if (render.billboardConstraints() != Display.BillboardConstraints.FIXED) return 1;
		if (state.outlineColor != 0 || state.nameTag != null || state.leashStates != null || state.displayFireAnimation) return 2;
		if (!state.shadowPieces.isEmpty()) return 3;
		// A minecart's new movement offsets its riders by something a moved record would not have.
		if (state.passengerOffset != null || entity.getVehicle() instanceof AbstractMinecart) return 4;
		if (entity.yRotO != entity.getYRot() || entity.xRotO != entity.getXRot()) return 5;
		return -1;
	}

	/** Why this frame's extracted displays could not be kept, or "" when all could. Starts the count over. */
	private static String takeRefusals() {
		StringBuilder line = new StringBuilder();
		for (int i = 0; i < REASONS.length; i++) {
			if (refusedNow[i] > 0) line.append(' ').append(REASONS[i]).append(' ').append(refusedNow[i]);
		}
		java.util.Arrays.fill(refusedNow, 0);
		return line.toString();
	}

	// ------------------------------------------------------------------ recording

	private static boolean recording;
	private static boolean instanced;
	private static double recordX, recordY, recordZ;
	private static int recordCount;
	private static float[] recordFloats = new float[FLOATS * 4];
	private static int[] recordInts = new int[INTS * 4];
	private static DisplayMesh[] recordMeshes = new DisplayMesh[4];

	public static boolean recording() {
		return recording;
	}

	/** Called as a display's submit starts. */
	public static void begin(DisplayEntityRenderState state) {
		DroStaticState carried = (DroStaticState) state;
		recording = carried.dro$eligible() && carried.dro$entity() != null;
		if (!recording) return;
		instanced = false;
		recordCount = 0;
		recordX = state.x;
		recordY = state.y;
		recordZ = state.z;
	}

	/** The display's mesh went down the instanced path; if it did not, vanilla drew something and nothing may be kept. */
	public static void instanced() {
		instanced = true;
	}

	/** One instance written for the display being recorded. */
	static void record(DisplayMesh mesh, PoseStack.Pose pose, int light, int overlay, int tintArgb, int backgroundTint) {
		if (recordCount == recordMeshes.length) {
			recordMeshes = java.util.Arrays.copyOf(recordMeshes, recordCount * 2);
			recordFloats = java.util.Arrays.copyOf(recordFloats, recordCount * 2 * FLOATS);
			recordInts = java.util.Arrays.copyOf(recordInts, recordCount * 2 * INTS);
		}
		Matrix4f m = pose.pose();
		Matrix3f n = pose.normal();
		float[] f = recordFloats;
		int o = recordCount * FLOATS;
		f[o] = m.m00();
		f[o + 1] = m.m01();
		f[o + 2] = m.m02();
		f[o + 3] = m.m03();
		f[o + 4] = m.m10();
		f[o + 5] = m.m11();
		f[o + 6] = m.m12();
		f[o + 7] = m.m13();
		f[o + 8] = m.m20();
		f[o + 9] = m.m21();
		f[o + 10] = m.m22();
		f[o + 11] = m.m23();
		// The part of the translation that is not the entity's own offset from the camera.
		f[o + 12] = m.m30() - (float) (recordX - camX);
		f[o + 13] = m.m31() - (float) (recordY - camY);
		f[o + 14] = m.m32() - (float) (recordZ - camZ);
		f[o + 15] = m.m33();
		f[o + 16] = n.m00();
		f[o + 17] = n.m01();
		f[o + 18] = n.m02();
		f[o + 19] = n.m10();
		f[o + 20] = n.m11();
		f[o + 21] = n.m12();
		f[o + 22] = n.m20();
		f[o + 23] = n.m21();
		f[o + 24] = n.m22();
		int i = recordCount * INTS;
		recordInts[i] = light;
		recordInts[i + 1] = overlay;
		recordInts[i + 2] = tintArgb;
		recordInts[i + 3] = backgroundTint;
		recordMeshes[recordCount++] = mesh;
	}

	/** Whether the display just submitted drew entirely through instances that can be written again. */
	public static boolean recordingValid() {
		return recording && instanced && recordCount > 0;
	}

	/** Keeps what was recorded on the entity. {@code box} is what vanilla's frustum test would use, or null for none. */
	public static void commit(DisplayEntityRenderState state, AABB box) {
		recording = false;
		Display entity = ((DroStaticState) state).dro$entity();
		DroStaticHolder holder = (DroStaticHolder) entity;
		Entry entry = holder.dro$staticEntry();
		if (entry == null) entry = new Entry();

		entry.generation = DisplayInstancing.manager().cache().generation();
		entry.tick = entity.level().getGameTime();
		entry.entity = entity;
		entry.x = state.x;
		entry.y = state.y;
		entry.z = state.z;
		entry.culled = box != null;
		entry.box = box;
		entry.viewRange = ((DisplayViewRangeAccessor) entity).dro$viewRange();
		entry.bx = entity.blockPosition().getX();
		entry.by = entity.blockPosition().getY();
		entry.bz = entity.blockPosition().getZ();
		int n = recordCount;
		if (entry.count != n) {
			entry.floats = new float[n * FLOATS];
			entry.ints = new int[n * INTS];
			entry.meshes = new DisplayMesh[n];
		}
		entry.count = n;
		System.arraycopy(recordFloats, 0, entry.floats, 0, n * FLOATS);
		System.arraycopy(recordInts, 0, entry.ints, 0, n * INTS);
		System.arraycopy(recordMeshes, 0, entry.meshes, 0, n);
		java.util.Arrays.fill(recordMeshes, 0, n, null);
		holder.dro$staticEntry(entry);
	}

	/** The display drew something a record cannot stand for; whatever was kept from before is out of date. */
	public static void abort(DisplayEntityRenderState state) {
		recording = false;
		Display entity = ((DroStaticState) state).dro$entity();
		if (entity != null) ((DroStaticHolder) entity).dro$staticEntry(null);
	}
}
//?}
