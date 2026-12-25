package kite.ultimateentityrenderer.client.instancing;

//? if >=26.2 {

import com.mojang.blaze3d.systems.RenderSystem;
//? if >=26.3 {
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
//?} else {
/*import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
*///?}
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import kite.ultimateentityrenderer.client.duck.DroStaticHolder;
import kite.ultimateentityrenderer.client.mixin.ClientLevelTickingAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Static displays that have stayed unchanged are taken out of the frame altogether: their records sit in one
 * GPU buffer per chunk section and mesh, written when the section's set changes, and vanilla's entity loop
 * no longer sees them. A frame costs one visibility test per section instead of one per display.
 *
 * <p>A record holds positions relative to the section; the offset from the camera is the draw's ModelOffset,
 * and the view range is applied by the vertex shader, which finds the entity's position in the unused fourth
 * row of the model matrix. Anything that would drop a kept record puts the display back ({@link #unpark}).
 * Light is the one input nothing announces, so a slice of the parked displays is checked each frame.
 *
 * <p>ponytail: a section that changes is uploaded whole; write only the changed slots if that shows up.
 */
public final class ParkedDisplays {
	private ParkedDisplays() {
	}

	/** The time it takes to look at every parked display's light once. */
	private static final long LIGHT_CYCLE_NANOS = 1_000_000_000L;

	private record Key(long section, float range) {
	}

	static final class Bucket {
		final Key key;
		final int x, y, z;
		final ArrayList<StaticDisplays.Entry> members = new ArrayList<>();
		final List<Draw> draws = new ArrayList<>();
		boolean dirty = true;
		/** What the frustum is asked about; null when a member is never culled. */
		AABB box;

		Bucket(Key key, int x, int y, int z) {
			this.key = key;
			this.x = x;
			this.y = y;
			this.z = z;
		}
	}

	/** One instanced draw of a section: every member's records of one mesh layer. */
	static final class Draw {
		DisplayMesh display;
		int layer;
		GpuBuffer buffer;
		int count;
		ByteBuffer staging;
	}

	/** Displays of one 8-block cell that are all beyond their view range: nothing to draw, only a distance to watch. */
	public static final class Dormant {
		final float range;
		/** The bounds of the positions of everything that has slept here; it only grows. */
		double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
		double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
		final ArrayList<Entity> members = new ArrayList<>();

		Dormant(float range) {
			this.range = range;
		}
	}

	private static final Map<Key, Dormant> DORMANT = new HashMap<>();
	private static final ArrayList<Entity> TO_SLEEP = new ArrayList<>();
	private static int asleep, frame;

	/** The entities vanilla's loop still walks, in the order they were added. */
	private static final ReferenceLinkedOpenHashSet<Entity> AWAKE = new ReferenceLinkedOpenHashSet<>();
	private static final Map<Key, Bucket> BUCKETS = new HashMap<>();
	private static final ArrayList<StaticDisplays.Entry> PARKED = new ArrayList<>();
	private static final ArrayList<StaticDisplays.Entry> TO_PARK = new ArrayList<>();
	private static final List<Bucket> visible = new ArrayList<>();
	private static ClientLevel level;
	private static long generation;
	private static int lightCursor;
	private static long lastCheck;
	private static long meshStamp;

	public static int count() {
		return PARKED.size();
	}

	/** What vanilla's loop should walk instead of every entity. */
	static Iterable<Entity> awake(Iterable<Entity> all, long meshGeneration) {
		ClientLevel now = Minecraft.getInstance().level;
		if (now != level || meshGeneration != generation || now != null && AWAKE.size() + PARKED.size() + asleep != now.getEntityCount()) {
			clear();
			level = now;
			generation = meshGeneration;
			for (Entity entity : all) AWAKE.add(entity);
		}
		return AWAKE;
	}

	public static void added(Entity entity) {
		if (level != null && entity.level() == level) AWAKE.add(entity);
	}

	public static void removed(Entity entity) {
		StaticDisplays.Entry entry = ((DroStaticHolder) entity).dro$staticEntry();
		if (entry != null && entry.bucket != null) unpark(entry);
		wake(entity);
		AWAKE.remove(entity);
	}

	/** Everything goes back to vanilla's loop: instancing is off, the level changed or the meshes are gone. */
	public static void clear() {
		boolean same = level == Minecraft.getInstance().level;
		for (StaticDisplays.Entry entry : PARKED) {
			entry.bucket = null;
			if (same) ticking(entry.entity, true);
		}
		PARKED.clear();
		TO_PARK.clear();
		for (Bucket bucket : BUCKETS.values()) close(bucket);
		BUCKETS.clear();
		for (Dormant dormant : DORMANT.values()) {
			for (Entity entity : dormant.members) {
				((DroStaticHolder) entity).dro$dormant(null);
				if (same) ticking(entity, true);
			}
		}
		DORMANT.clear();
		TO_SLEEP.clear();
		asleep = 0;
		visible.clear();
		AWAKE.clear();
		level = null;
	}

	/** Noted while the loop runs; the set it walks is changed afterwards, in {@link #parkNoted}. */
	static void note(StaticDisplays.Entry entry) {
		TO_PARK.add(entry);
	}

	/** Noted like {@link #note}: an idle display with nothing recorded that is beyond its view range. */
	static void noteOutOfRange(Entity entity) {
		// One at the edge of its range cannot sleep yet and stays in the loop: asking every frame is waste.
		if ((entity.getId() + frame & 31) == 0) TO_SLEEP.add(entity);
	}

	private static double distanceSquared(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
			double camX, double camY, double camZ) {
		double dx = Math.max(0.0, Math.max(minX - camX, camX - maxX));
		double dy = Math.max(0.0, Math.max(minY - camY, camY - maxY));
		double dz = Math.max(0.0, Math.max(minZ - camZ, camZ - maxZ));
		return dx * dx + dy * dy + dz * dz;
	}

	/** Puts noted displays to sleep and wakes the cells that the camera has come within range of. */
	static void sleepAndWake(double camX, double camY, double camZ) {
		frame++;
		double scale = Entity.getViewScale() * 64.0;
		for (Entity entity : TO_SLEEP) {
			float range = ((DroStaticHolder) entity).dro$viewRange();
			double reach = range * scale;
			double x = entity.getX(), y = entity.getY(), z = entity.getZ();
			Key key = new Key(net.minecraft.core.BlockPos.asLong((int) Math.floor(x) >> 3, (int) Math.floor(y) >> 3,
					(int) Math.floor(z) >> 3), range);
			Dormant dormant = DORMANT.get(key);
			if (dormant == null) DORMANT.put(key, dormant = new Dormant(range));
			double minX = Math.min(dormant.minX, x), minY = Math.min(dormant.minY, y), minZ = Math.min(dormant.minZ, z);
			double maxX = Math.max(dormant.maxX, x), maxY = Math.max(dormant.maxY, y), maxZ = Math.max(dormant.maxZ, z);
			// Bounds that reach into range would wake the cell at once: such a display stays in the loop.
			if (distanceSquared(minX, minY, minZ, maxX, maxY, maxZ, camX, camY, camZ) < reach * reach) {
				continue;
			}
			if (!AWAKE.remove(entity)) continue;
			dormant.minX = minX;
			dormant.minY = minY;
			dormant.minZ = minZ;
			dormant.maxX = maxX;
			dormant.maxY = maxY;
			dormant.maxZ = maxZ;
			dormant.members.add(entity);
			((DroStaticHolder) entity).dro$dormant(dormant);
			ticking(entity, false);
			asleep++;
		}
		TO_SLEEP.clear();
		for (var it = DORMANT.values().iterator(); it.hasNext();) {
			Dormant dormant = it.next();
			double reach = dormant.range * scale;
			if (!dormant.members.isEmpty() && distanceSquared(dormant.minX, dormant.minY, dormant.minZ,
					dormant.maxX, dormant.maxY, dormant.maxZ, camX, camY, camZ) >= reach * reach) {
				continue;
			}
			for (Entity entity : dormant.members) {
				((DroStaticHolder) entity).dro$dormant(null);
				AWAKE.add(entity);
				ticking(entity, true);
				asleep--;
			}
			it.remove();
		}
	}

	/** Takes a display out of, or puts it back into, the list vanilla ticks. */
	private static void ticking(Entity entity, boolean ticks) {
		if (level == null) return;
		var list = ((ClientLevelTickingAccessor) level).dro$ticking();
		if (ticks) list.add(entity);
		else list.remove(entity);
	}

	/** A sleeping display changed, moved or is gone. */
	public static void wake(Entity entity) {
		DroStaticHolder holder = (DroStaticHolder) entity;
		Dormant dormant = holder.dro$dormant();
		if (dormant == null) return;
		holder.dro$dormant(null);
		// ponytail: a linear removal; an index on the entity if a whole dormant section ever moves at once.
		dormant.members.remove(entity);
		asleep--;
		if (!entity.isRemoved()) {
			AWAKE.add(entity);
			ticking(entity, true);
		}
	}

	/** Whether every layer the record draws can be drawn out of order and without per-frame work. */
	static boolean parkable(StaticDisplays.Entry entry) {
		if (!(entry.entity instanceof Display) || entry.entity instanceof Display.TextDisplay) return false;
		for (int i = 0; i < entry.count; i++) {
			DisplayMesh mesh = entry.meshes[i];
			for (int layer = 0; layer < mesh.layerCount(); layer++) {
				RenderLayerInfo info = mesh.layerInfo(layer);
				if (mesh.layerSorted(layer) || info.glint() != null || !info.depthTest() || mesh.instancedMesh(layer) == null) {
					return false;
				}
			}
		}
		return true;
	}

	static void parkNoted() {
		for (StaticDisplays.Entry entry : TO_PARK) {
			if (entry.bucket != null) continue;
			Key key = new Key(net.minecraft.core.SectionPos.asLong(entry.bx >> 4, entry.by >> 4, entry.bz >> 4), entry.viewRange);
			Bucket bucket = BUCKETS.computeIfAbsent(key, k -> new Bucket(k, entry.bx >> 4 << 4, entry.by >> 4 << 4, entry.bz >> 4 << 4));
			entry.bucket = bucket;
			entry.memberIndex = bucket.members.size();
			bucket.members.add(entry);
			bucket.dirty = true;
			entry.parkedIndex = PARKED.size();
			PARKED.add(entry);
			AWAKE.remove(entry.entity);
			ticking(entry.entity, false);
		}
		TO_PARK.clear();
	}

	public static void unpark(StaticDisplays.Entry entry) {
		Bucket bucket = entry.bucket;
		entry.bucket = null;
		StaticDisplays.Entry last = bucket.members.remove(bucket.members.size() - 1);
		if (last != entry) {
			bucket.members.set(entry.memberIndex, last);
			last.memberIndex = entry.memberIndex;
		}
		bucket.dirty = true;
		StaticDisplays.Entry moved = PARKED.remove(PARKED.size() - 1);
		if (moved != entry) {
			PARKED.set(entry.parkedIndex, moved);
			moved.parkedIndex = entry.parkedIndex;
		}
		if (!entry.entity.isRemoved()) {
			AWAKE.add(entry.entity);
			ticking(entry.entity, true);
		}
	}

	/** Puts back the displays whose light is no longer what was recorded: every one is looked at about once a second. */
	private static void checkSome() {
		Minecraft client = Minecraft.getInstance();
		long now = System.nanoTime();
		long passed = Math.min(now - lastCheck, LIGHT_CYCLE_NANOS / 10);
		lastCheck = now;
		int n = (int) Math.min(PARKED.size(), PARKED.size() * passed / LIGHT_CYCLE_NANOS + 1);
		for (int i = 0; i < n && !PARKED.isEmpty(); i++) {
			if (--lightCursor < 0 || lightCursor >= PARKED.size()) lightCursor = PARKED.size() - 1;
			StaticDisplays.Entry entry = PARKED.get(lightCursor);
			if (client.getEntityRenderDispatcher().getPackedLightCoords(entry.entity, 1.0F) != entry.ints[0]) {
				// Old enough that the loop redoes it at once.
				entry.tick = Long.MIN_VALUE / 2;
				unpark(entry);
			}
		}
	}

	// ------------------------------------------------------------------ the frame

	/** Picks the sections this frame draws, and keeps their meshes from being evicted. */
	static int collect(DisplayInstanceManager manager, double camX, double camY, double camZ, Frustum frustum,
			StaticDisplays.Sections sections) {
		visible.clear();
		// The mesh cache was wiped or evicted some (a parked mesh that is out of sight counts as unused): the
		// records pointing at them go back to the loop, which redoes them. Both counters only grow.
		long stamp = manager.cache().generation() + manager.cache().evictions();
		if (stamp != meshStamp) {
			meshStamp = stamp;
			unparkClosed();
		}
		if (PARKED.isEmpty()) return 0;
		checkSome();
		int shown = 0;
		for (var it = BUCKETS.values().iterator(); it.hasNext();) {
			Bucket bucket = it.next();
			if (bucket.members.isEmpty()) {
				close(bucket);
				it.remove();
				continue;
			}
			double range = bucket.key.range * 64.0 * Entity.getViewScale();
			if (distanceSquared(bucket.x, bucket.y, bucket.z, bucket.x + 16, bucket.y + 16, bucket.z + 16, camX, camY, camZ)
					>= range * range) {
				continue;
			}
			if (!sections.dro$sectionVisible(bucket.x, bucket.y, bucket.z)) continue;
			if (bucket.dirty) rebuild(bucket);
			if (bucket.box != null && !frustum.isVisible(bucket.box)) continue;
			for (Draw draw : bucket.draws) manager.keep(draw.display);
			visible.add(bucket);
			shown += bucket.members.size();
		}
		return shown;
	}

	private static void unparkClosed() {
		// Backwards: unpark fills the hole with the last entry, which has been looked at already.
		for (int i = PARKED.size() - 1; i >= 0; i--) {
			StaticDisplays.Entry entry = PARKED.get(i);
			for (int m = 0; m < entry.count; m++) {
				if (!entry.meshes[m].isSupported()) {
					unpark(entry);
					break;
				}
			}
		}
	}

	private static void rebuild(Bucket bucket) {
		bucket.dirty = false;
		close(bucket);
		Map<InstancedMesh, Draw> byMesh = new IdentityHashMap<>();
		AABB box = null;
		boolean culled = true;
		for (StaticDisplays.Entry entry : bucket.members) {
			if (!entry.culled) culled = false;
			else box = box == null ? entry.box : box.minmax(entry.box);
			for (int i = 0; i < entry.count; i++) {
				DisplayMesh mesh = entry.meshes[i];
				for (int layer = 0; layer < mesh.layerCount(); layer++) {
					Draw draw = byMesh.get(mesh.instancedMesh(layer));
					if (draw == null) {
						draw = new Draw();
						draw.display = mesh;
						draw.layer = layer;
						draw.staging = MemoryUtil.memAlloc(64 * DisplayVertexFormat.INSTANCE_STRIDE);
						byMesh.put(mesh.instancedMesh(layer), draw);
						bucket.draws.add(draw);
					}
					int at = draw.count++ * DisplayVertexFormat.INSTANCE_STRIDE;
					if (at + DisplayVertexFormat.INSTANCE_STRIDE > draw.staging.capacity()) {
						draw.staging = MemoryUtil.memRealloc(draw.staging, draw.staging.capacity() * 2);
					}
					int k = i * 4;
					int tint = mesh.layerInfo(layer).background() ? entry.ints[k + 3] : entry.ints[k + 2];
					float ex = (float) (entry.x - bucket.x);
					float ey = (float) (entry.y - bucket.y);
					float ez = (float) (entry.z - bucket.z);
					DisplayInstanceManager.writeRecorded(
							draw.staging, at, entry.floats, i * 25, ex, ey, ez, entry.ints[k], entry.ints[k + 1], tint);
					draw.staging.putFloat(at + 12, ex);
					draw.staging.putFloat(at + 28, ey);
					draw.staging.putFloat(at + 44, ez);
				}
			}
		}
		bucket.box = culled ? box : null;
		for (Draw draw : bucket.draws) {
			draw.staging.position(0).limit(draw.count * DisplayVertexFormat.INSTANCE_STRIDE);
			draw.buffer = RenderSystem.getDevice().createBuffer(() -> "Parked displays", GpuBuffer.USAGE_VERTEX, draw.staging);
			MemoryUtil.memFree(draw.staging);
			draw.staging = null;
		}
	}

	private static void close(Bucket bucket) {
		for (Draw draw : bucket.draws) if (draw.buffer != null) draw.buffer.close();
		bucket.draws.clear();
	}

	static List<Bucket> visible() {
		return visible;
	}

	/** One transform per visible section: the view, the section's offset from the camera and the view range. */
	static GpuBufferSlice[] transforms(double camX, double camY, double camZ) {
		GpuBufferSlice[] slices = new GpuBufferSlice[visible.size()];
		for (int i = 0; i < slices.length; i++) {
			Bucket bucket = visible.get(i);
			double range = bucket.key.range * 64.0 * Entity.getViewScale();
			slices[i] = RenderSystem.getDynamicUniforms().writeTransform(
					RenderSystem.getModelViewMatrixCopy(), new Vector4f(1, 1, 1, 1),
					new Vector3f((float) (bucket.x - camX), (float) (bucket.y - camY), (float) (bucket.z - camZ)),
					new Matrix4f().m30((float) (range * range)));
		}
		return slices;
	}
}
//?}
