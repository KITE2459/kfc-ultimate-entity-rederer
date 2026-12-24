package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumerProvider;
import kite.ultimateentityrenderer.client.cache.LayerBuffers;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import com.mojang.blaze3d.vertex.PoseStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Key -> uploaded mesh.
 *
 * <p>Capture is the same for every display type: run the renderer once against an identity matrix
 * and record what comes out. The caller supplies that one call as a lambda, which is the whole
 * reason block, item and text displays need no separate code paths here.
 */
public final class DisplayMeshCache {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/instancing");

	/** Stored for keys we tried and could not instance, so we do not retry every frame. */
	private static final DisplayMesh UNSUPPORTED = DisplayMesh.unsupported();

	@FunctionalInterface
	public interface Capture {
		/** @return false when the display used something the capture cannot reproduce, so no mesh is built. */
		boolean draw(PoseStack matrices, LayerBuffers buffers);
	}

	/**
	 * Rewrites captured vertex colours in place before upload. Used where a colour is not really
	 * part of the geometry: text bakes its opacity and background colour into vertices, so those
	 * are flattened here and reapplied per instance instead.
	 */
	@FunctionalInterface
	public interface ColorNormalizer {
		void normalize(RenderType layer, boolean background, int[] packedColors, int vertexCount);
	}

	/**
	 * Insertion ordered on purpose. Blended geometry that also writes depth depends on draw order,
	 * and a HashMap can reshuffle its iteration order whenever a key is added - which showed up as
	 * text shimmering from one frame to the next.
	 */
	private final Map<DisplayMeshKey, DisplayMesh> meshes = new LinkedHashMap<>();

	/**
	 * @return what has been decided for this key - its mesh, or the unsupported placeholder - or null for a
	 * key never built or still waiting (a head whose skin has not arrived). Lets a caller skip building a
	 * capture for a mesh that will not be captured again.
	 */
	public DisplayMesh known(DisplayMeshKey key) {
		return meshes.get(key);
	}

	public DisplayMesh get(DisplayMeshKey key, Capture capture) {
		return get(key, capture, null, null);
	}

	public DisplayMesh get(DisplayMeshKey key, Capture capture, ColorNormalizer normalizer) {
		return get(key, capture, normalizer, null);
	}

	/**
	 * @return the mesh for this key, or {@code null} when the caller must fall back to vanilla.
	 *
	 * <p>Records a reason for every refusal but never counts one. The caller counts every null it
	 * gets back, so counting here as well reported the same display twice - and only on the paths
	 * that did it, which made the reasons impossible to compare against each other.
	 */
	public DisplayMesh get(
			DisplayMeshKey key, Capture capture, ColorNormalizer normalizer, DisplayMesh.LayerFilter filter) {
		DisplayMesh existing = meshes.get(key);
		if (existing != null) {
			return existing.isSupported() ? existing : null;
		}

		// A key that keeps coming back unstable is throttled rather than abandoned: re-capturing every
		// frame for a head that is genuinely on the default skin would cost more than the instancing
		// saves, but giving up entirely is what made displays vanish.
		Integer attempts = pendingAttempts.get(key);
		if (attempts != null && attempts > RETRY_EVERY_FRAME_ATTEMPTS && attempts % RETRY_INTERVAL != 0) {
			pendingAttempts.put(key, attempts + 1);
			reject(key, "skin-pending");
			return null;
		}

		DroConfig.Instancing cfg = DroConfig.get().instancing;

		// Requested, not performed. Clearing here would delete the GL objects of meshes already
		// submitted this frame, leaving displays that were counted as drawn pointing at vertex
		// arrays the driver no longer knows. The cache runs slightly over for the rest of the frame
		// instead, and is emptied at the start of the next one.
		if (meshes.size() >= cfg.maxMeshes) evictRequested = true;

		DisplayMesh built = build(key, capture, normalizer, filter, cfg.maxVerticesPerMesh);

		// Recorded here rather than at the end, where it ran after the checks below had nulled the
		// mesh out and overwrote the more specific reason they had just set.
		if (built == null) reject(key, key.getClass().getSimpleName().toLowerCase() + "-unsupported: " + buildFailure);

		if (built != null
				&& DroConfig.get().instancing.defaultFontOnly
				&& built.usesNonDefaultFont()) {
			built.close();
			built = null;
			reject(key, "non-default-font");
		}

		// Not for a model part. Its key holds the render type, which is made for one texture, so a skin that
		// arrives later is simply a different key and nothing stale is ever baked in. Applying the test
		// here read every player on a default skin as "still loading" and recaptured it every frame.
		if (built != null && !(key instanceof DisplayMeshKey.ModelPart) && !built.isStable()) {
			// A player head whose skin has not arrived yet. Draw it the vanilla way and do not
			// commit the mesh; re-capturing later is how it picks the real skin up.
			//
			// Never committed, however long it takes. Committing an unstable mesh bakes in a
			// texture that is still a placeholder: the draw then succeeds with a blank sampler and
			// the alpha cutout throws every fragment away, so the display goes invisible rather
			// than merely un-instanced. A head that is genuinely on the default skin stays on the
			// vanilla path forever, which costs some speed but is always correct.
			built.close();
			pendingAttempts.merge(key, 1, Integer::sum);
			reject(key, "skin-pending");
			return null;
		}

		pendingAttempts.remove(key);
		meshes.put(key, built == null ? UNSUPPORTED : built);
		return built;
	}

	/**
	 * Why keys were turned away, counted by reason.
	 *
	 * <p>"Some displays are not instanced" is impossible to act on without this: a rejection can come
	 * from an animated sprite, a non-default font, geometry that is not quads, a layer that could not
	 * be described, or a skin that never resolved, and they need completely different fixes.
	 */
	private final Map<DisplayMeshKey, String> rejectionReasons = new HashMap<>();
	private final Map<String, Integer> rejectedThisFrame = new LinkedHashMap<>();
	private final Map<String, Integer> rejectedLastFrame = new LinkedHashMap<>();

	private void reject(DisplayMeshKey key, String reason) {
		rejectionReasons.put(key, reason);
		logOnce(reason, describe(key));
	}

	/**
	 * Distinct reasons already written to the log, kept for the whole session (a cache wipe does not
	 * forget them). Capped: a reason built from a varying number would otherwise grow it without limit.
	 */
	private final Set<String> loggedReasons = new HashSet<>();
	private static final int MAX_LOGGED_REASONS = 256;
	private static final Logger NOT_INSTANCED = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/not-instanced");

	/** Writes a "not instanced" reason the first time it is seen and never again, with what it was first seen on. */
	private void logOnce(String reason, String firstSeenOn) {
		if (reason == null || !DroConfig.get().debug.logNotInstanced) return;
		if (loggedReasons.size() >= MAX_LOGGED_REASONS || !loggedReasons.add(reason)) return;
		NOT_INSTANCED.info("not instanced: {}{}", reason, firstSeenOn == null ? "" : " (first seen on " + firstSeenOn + ")");
	}

	private static String describe(DisplayMeshKey key) {
		try {
			return switch (key) {
				case DisplayMeshKey.Block block -> "block " + block.state();
				case DisplayMeshKey.Item item -> "item " + item.item() + " as " + item.context();
				case DisplayMeshKey.TextContent text -> {
					String shown = text.text().getString();
					yield "text \"" + (shown.length() > 40 ? shown.substring(0, 40) + "..." : shown) + "\"";
				}
				case DisplayMeshKey.ModelPart part -> "entity model part, render type " + part.renderType();
				//? if >=1.21.4 {
				case DisplayMeshKey.Held held -> "held item as " + held.context();
				//?} else {
				/*case DisplayMeshKey.HeldModel held -> "held item " + held.item().item() + " as " + held.item().context();
				*///?}
				case DisplayMeshKey.Painting painting -> "painting " + painting.front();
				case DisplayMeshKey.PaintingSegment segment -> "painting block of " + segment.front();
				case DisplayMeshKey.Frame frame -> "item frame frame";
			};
		} catch (RuntimeException e) {
			return key.getClass().getSimpleName();
		}
	}

	/** Counts one fallback for this frame. Called from the render path, not from the build. */
	void countFallback(DisplayMeshKey key) {
		String reason = rejectionReasons.get(key);
		rejectedThisFrame.merge(reason == null ? "unknown" : reason, 1, Integer::sum);
	}

	/** A display that never reached the cache, with the reason it was left to vanilla. Shown on F3. */
	public void countSkip(String reason) {
		countSkip(reason, null);
	}

	/** As {@link #countSkip(String)}, with what to write in the log the first time this reason is seen. */
	public void countSkip(String reason, String firstSeenOn) {
		rejectedThisFrame.merge(reason, 1, Integer::sum);
		logOnce(reason, firstSeenOn);
	}

	void beginFrameCounters() {
		// The screen state is built before this frame's displays are submitted, so what it can show is
		// the frame before; keep that one until the next swap.
		rejectedLastFrame.clear();
		rejectedLastFrame.putAll(rejectedThisFrame);
		rejectedThisFrame.clear();
	}

	/**
	 * @return one entry per reason, counted for the frame just drawn.
	 *
	 * <p>Per frame rather than lifetime totals: a running total keeps climbing long after whatever
	 * caused it left the screen, so it cannot answer "is this fixed" or "what is wrong right now".
	 */
	public java.util.List<String> rejectionLines() {
		java.util.List<String> lines = new java.util.ArrayList<>(rejectedLastFrame.size());
		for (Map.Entry<String, Integer> entry : rejectedLastFrame.entrySet()) {
			lines.add(entry.getKey() + " " + entry.getValue());
		}
		return lines;
	}

	/** Skins normally resolve within a few frames, so the first attempts are made back to back. */
	private static final int RETRY_EVERY_FRAME_ATTEMPTS = 60;

	/** After that, one capture every this many frames - enough to notice a late skin, cheap enough. */
	private static final int RETRY_INTERVAL = 40;

	private final Map<DisplayMeshKey, Integer> pendingAttempts = new HashMap<>();

	private DisplayMesh build(
			DisplayMeshKey key, Capture capture, ColorNormalizer normalizer, DisplayMesh.LayerFilter filter, int maxVertices) {
		totalBuilds++;

		long profileStart = kite.ultimateentityrenderer.client.DroProfiler.begin();
		try {
			return buildProfiled(key, capture, normalizer, filter, maxVertices);
		} finally {
			kite.ultimateentityrenderer.client.DroProfiler.end(
					kite.ultimateentityrenderer.client.DroProfiler.Section.MESH_BUILD, profileStart);
		}
	}

	/**
	 * Keys whose empty capture means the thing really draws nothing: text with no glyphs, a block with
	 * no model, an item whose model has no geometry (a pack can make an item invisible). A refusal never
	 * reaches the check, so an empty result here is the vanilla renderer writing no vertices either.
	 */
	private static boolean drawsNothingWhenEmpty(DisplayMeshKey key) {
		return key instanceof DisplayMeshKey.TextContent
				|| key instanceof DisplayMeshKey.Block
				//? if >=1.21.5 {
				|| key instanceof DisplayMeshKey.Held
				//?}
				|| key instanceof DisplayMeshKey.Item;
	}

	private DisplayMesh buildProfiled(
			DisplayMeshKey key, Capture capture, ColorNormalizer normalizer, DisplayMesh.LayerFilter filter, int maxVertices) {

		try {
			CapturingVertexConsumerProvider provider = new CapturingVertexConsumerProvider(maxVertices);
			//? if >=1.21.9 {
			kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector.lastRefusal = "";
			//?} else {
			/*kite.ultimateentityrenderer.client.cache.CapturingBufferSource.lastRefusal = "";
			*///?}
			buildFailure = "capture refused";
			if (!capture.draw(new PoseStack(), provider)) {
				//? if >=1.21.9 {
				buildFailure = "capture refused: " + kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector.lastRefusal;
				//?} else {
				/*buildFailure = "capture refused: " + kite.ultimateentityrenderer.client.cache.CapturingBufferSource.lastRefusal;
				*///?}
				return null;
			}

			CapturedBlockModel captured = provider.build();
			if (captured == null) {
				buildFailure = "too many vertices";
				return null;
			}

			if (normalizer != null) {
				for (int index = 0; index < captured.layerCount(); index++) {
					normalizer.normalize(
							captured.layer(index), captured.isBackground(index), captured.intData(index), captured.vertexCount(index));
				}
			}

			// A capture with no vertices is "draw nothing", not "could not capture", for the keys listed in
			// drawsNothingWhenEmpty. Everything else that comes back empty stays unsupported, because there
			// an empty capture can mean something was dropped. A refusal never gets here; it returned above.
			if (captured.layerCount() == 0 && drawsNothingWhenEmpty(key)) {
				return DisplayMesh.empty();
			}

			DisplayMesh mesh = DisplayMesh.from(captured, filter, key instanceof DisplayMeshKey.ModelPart modelPart && modelPart.faded());
			if (!mesh.isSupported()) buildFailure = DisplayMesh.failure;
			return mesh.isSupported() ? mesh : null;
		} catch (Throwable t) {
			LOGGER.warn("Could not build an instanced mesh; that display falls back to the vanilla path", t);
			return null;
		}
	}

	/**
	 * Resets only the meshes that actually received instances last frame.
	 *
	 * <p>The cache holds every mesh ever seen, which for a busy scene is far more than are on screen
	 * at once; walking all of them each frame to zero counters that were already zero is wasted work.
	 *
	 * @return true when the cache was wiped, so the caller can drop what it owned alongside it.
	 */
	public boolean beginFrame(java.util.List<DisplayMesh> activeLastFrame) {
		if (clearRequested) {
			clearRequested = false;
			clears++;
			// Bounded palettes are the normal case; overflowing means something unexpected, so
			// start clean rather than grow without limit.
			clear();
			return true;
		}

		// As in the pool budget, the limit is on meshes that are not being drawn.
		if (evictRequested && meshes.size() - activeLastFrame.size() >= DroConfig.get().instancing.maxMeshes) evictRequested = false;
		else {
			for (DisplayMesh mesh : activeLastFrame) mesh.beginFrame();
			return false;
		}
		// Over budget: drop what last frame did not draw and keep the rest, so displays that stay put keep
		// their meshes (and the static records that point at them). A whole wipe here made every static
		// display redo itself at once, which showed as a flicker whenever some key kept changing.
		java.util.Set<DisplayMesh> keep = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		keep.addAll(activeLastFrame);
		for (var it = meshes.values().iterator(); it.hasNext();) {
			DisplayMesh mesh = it.next();
			if (mesh == UNSUPPORTED || keep.contains(mesh)) continue;
			mesh.close();
			it.remove();
		}
		evictions++;
		evictedNow = true;
		for (DisplayMesh mesh : activeLastFrame) mesh.beginFrame();
		return false;
	}

	/** For the owner of the pooled meshes, whose size this cache cannot see. */
	public void requestClear() {
		clearRequested = true;
	}

	private boolean clearRequested;
	private boolean evictRequested;
	private long evictions;
	private boolean evictedNow;

	/** True once after an eviction: what holds meshes (model plans) must drop them. */
	public boolean takeEvicted() {
		boolean e = evictedNow;
		evictedNow = false;
		return e;
	}

	public long evictions() {
		return evictions;
	}
	private String buildFailure = "";


	public int size() {
		return meshes.size();
	}

	/**
	 * Total meshes ever built. Standing still with an unchanging scene this must stop climbing; if
	 * it keeps rising, a key is not comparing equal to itself between frames and the cache is
	 * rebuilding geometry every frame instead of reusing it.
	 */
	public long totalBuilds() {
		return totalBuilds;
	}

	private long totalBuilds;

	/**
	 * How often the whole cache was thrown away for overflowing.
	 *
	 * <p>Every mesh it holds owns GL objects, so a wipe deletes vertex arrays that meshes already
	 * submitted this frame are still pointing at. Anything above zero here is a fault on its own.
	 */
	public long clears() {
		return clears;
	}

	private long clears;

	/** Keys we captured but could not instance; they are drawn by the CPU path instead. */
	public int rejectedCount() {
		int rejected = 0;
		for (DisplayMesh mesh : meshes.values()) {
			if (!mesh.isSupported()) rejected++;
		}
		return rejected;
	}

	/** Counts wipes: what held a mesh from before one holds a closed mesh. */
	public long generation() {
		return generation;
	}

	private long generation;

	public void clear() {
		generation++;
		for (DisplayMesh mesh : meshes.values()) {
			mesh.close();
		}
		meshes.clear();
		pendingAttempts.clear();
		rejectionReasons.clear();
		rejectedThisFrame.clear();
	}
}
//?}
