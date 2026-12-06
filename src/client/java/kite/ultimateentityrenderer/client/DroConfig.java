package kite.ultimateentityrenderer.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonIOException;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Plain JSON configuration. No external dependencies - uses the Gson instance that ships with
 * Minecraft. The file lives at {@code config/kfc-ultimate-entity-renderer.json}.
 *
 * <p>The sections mirror how a display is drawn: {@link Culling} decides whether it is drawn at all,
 * {@link Instancing} draws it on the GPU, and anything instancing declines goes to the vanilla
 * renderer. {@link Light} is a memo on the light lookup that both paths share. Anything that costs
 * frame time to measure lives in {@link Debug}.
 */
public final class DroConfig {
	public static final String FILE_NAME = "kfc-ultimate-entity-renderer.json";
	/** The file name from before the mod was renamed; read once so nobody's settings are lost. */
	private static final String OLD_FILE_NAME = "kfc-display-render-opti.json";
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private static DroConfig instance;

	// ---------------------------------------------------------------------------------------
	// Sections
	// ---------------------------------------------------------------------------------------

	/** Master switch. When false the mod behaves exactly like vanilla. */
	public boolean enabled = true;

	/**
	 * What to do with textures that animate - fire, sea lanterns, lava, portals.
	 *
	 * <p>An animated sprite keeps a fixed place in the atlas, so an instanced mesh stays correct; what
	 * it cannot do is keep the sprite advancing, because Sodium only advances the ones marked during
	 * the frame and marking normally happens when the renderer reads a quad the instanced path never
	 * reads.
	 */
	public AnimatedTexturePolicy animatedTextures = AnimatedTexturePolicy.AUTO;

	/**
	 * 26.x: resolve a block display's model once per block state instead of for every display every frame;
	 * see {@code BlockDisplayModelCacheMixin}.
	 */
	public boolean cacheBlockModels = true;

	public Instancing instancing = new Instancing();
	public Light light = new Light();
	public Culling culling = new Culling();
	public Debug debug = new Debug();

	/**
	 * GPU instancing, the primary path. Uploads each distinct mesh once and then spends only a
	 * matrix per display per frame, so the cost tracks the number of displays rather than the number
	 * of vertices.
	 *
	 * <p>Suspends itself while a shader pack is on: instanced geometry is drawn with our own pipeline,
	 * which Iris cannot see, so it would be missing from the shadow and deferred passes. Runs on both
	 * the OpenGL and the Vulkan backend. Displays it declines are drawn by the vanilla renderer.
	 */
	public static final class Instancing {
		public boolean enabled = true;

		/**
		 * Per display type. Kept separate because they are the fastest way to bisect a visual bug:
		 * turning one off moves exactly that type back to the vanilla renderer, which says whether
		 * the fault is in the instanced path and for which kind of display.
		 */
		public boolean blockDisplays = true;

		public boolean itemDisplays = true;

		public boolean textDisplays = true;

		/**
		 * Dropped items, items in item frames and thrown items. Each copy drawn is one instance of the
		 * item's mesh, so a pile of the same item is a single draw.
		 */
		public boolean itemEntities = true;

		/**
		 * Things placed in the world: the frame of an item frame, and paintings. A painting is only
		 * instanced while all its blocks are lit alike; see {@code PaintingRendererMixin}.
		 */
		public boolean placedEntities = true;

		/**
		 * Block models that carry a Fabric {@code Mesh} - what mods such as greedy-meshing turn vanilla
		 * models into, so item frames and fire among them. Capturing one reimplements what the renderer
		 * does for it (checked in-game against Sodium); turn it off if a mesh model ever looks different
		 * from vanilla, and those displays are drawn by the vanilla path.
		 */
		public boolean fabricMeshes = true;

		/**
		 * Entity models - players, mobs, armour, boats, anything drawn from a tree of model parts. Each
		 * part is captured once and drawn as an instance with its own matrix. Layers it cannot reproduce
		 * (the glowing outline itself, and before 26.2 the whole glowing model; dissolve, some armour and model glint) always go to vanilla, as does a model with any
		 * part that will not capture.
		 */
		public boolean entityModels = true;

		/**
		 * Items in an entity's hands, third person. The pose comes from the holder's arm and the geometry
		 * from the model the item resolved to for that holder. Enchanted items are left to vanilla.
		 */
		public boolean heldItems = true;

		/**
		 * With a shader pack on (26.3, Sodium and Iris), block and item displays are drawn by the pack from
		 * geometry kept ready instead of being rebuilt every frame; see {@code PackReplay}.
		 */
		public boolean shaderPacks = true;

		/**
		 * 26.1 - 26.3: a display that stands still is drawn from the instances it produced before instead of being
		 * extracted and submitted again every frame; see {@code StaticDisplays}.
		 */
		public boolean staticDisplays = true;

		/** Layers that draw no texture at all, such as the text background quad. */
		public boolean untexturedLayers = true;

		/**
		 * Instances textures with half-transparent pixels without sorting them. Off: they are drawn sorted by
		 * distance (see SortedDraws).
		 */
		public boolean translucentTextures = false;

		/**
		 * Restricts text to the default font. Unifont glyphs used to come out smeared because the render
		 * type's own sampler was ignored; that is fixed, so this is off by default and stays as a switch
		 * for bisecting a font problem.
		 */
		public boolean defaultFontOnly = false;

		/**
		 * Uploaded meshes kept before the cache is emptied. One entry per distinct block state, item
		 * stack or text content on screen - a bounded palette in practice. Overflowing means
		 * something is generating keys that never repeat, so the cache starts clean rather than
		 * growing without limit.
		 */
		public int maxMeshes = 2048;

		/** Refuses to capture a single display larger than this, as a guard against a runaway model. */
		public int maxVerticesPerMesh = 16384;
	}

	/**
	 * Memoises the light value at a display's position instead of sampling it every frame. Applies to
	 * every display, whichever path draws it.
	 */
	public static final class Light {
		public boolean enabled = true;

		public int cacheEntries = 4096;
	}

	/**
	 * Frustum culling. Vanilla never culls displays at all - {@code canBeCulled} returns the value
	 * of {@code shouldRender}, which is false for the default zero-size bounding box, and in
	 * {@code EntityRenderer#shouldRender} false means "never cull". So this is added work, not a
	 * relaxation of vanilla's.
	 *
	 * <p>Deliberately not distance based. Karts race in a pack, so everything is close together and
	 * a distance cut would either do nothing or remove what the player is looking at.
	 */
	public static final class Culling {
		public boolean enabled = true;

		/** Slack added to every box, in blocks, so a display never pops at the screen edge. */
		public float margin = 1.0F;

		public float blockBaseRadius = 2.5F;

		public float itemBaseRadius = 2.5F;

		public float textBaseRadius = 3.0F;

		/**
		 * How fast a box shrinks back towards its measured size, per tick. A display that grew for
		 * one frame keeps the larger box briefly rather than snapping back and flickering.
		 */
		public float radiusShrinkPerTick = 0.10F;
	}

	/** Everything here costs frame time. Off by default, and meant to stay that way. */
	public static final class Debug {
		/** Adds the mod's counters to the F3 screen (switch the "stats" entry on in the F3 options too). */
		public boolean hudLines = false;

		public boolean logOnStartup = true;

		/**
		 * Splits the frame by stage and reports milliseconds for each, averaged over 30 frames.
		 *
		 * <p>Cheaper than the GL diagnostics - no driver synchronisation - but still two clock reads
		 * per display per stage, so it is a measurement mode rather than something to leave on. Worth
		 * turning on before changing anything for speed: instancing moved the cost around, and the
		 * stage that dominates now is not the one that used to.
		 */
		public boolean profile = false;

		/** Logs each render layer once with the raster state we read from it. */
		public boolean logRenderLayers = false;

		/**
		 * Writes each distinct "not instanced" reason to the log the first time it appears, with what it
		 * first appeared on, and never again. Costs a set lookup on the refusal path only.
		 */
		public boolean logNotInstanced = true;
	}

	public enum AnimatedTexturePolicy {
		/** Re-signal the sprites when that is possible, and fall back to vanilla when it is not. */
		AUTO,
		/** Always take the fast path, accepting that the animation may freeze. */
		CACHE,
		/** Never cache or instance anything that could animate. */
		BYPASS
	}

	// ---------------------------------------------------------------------------------------
	// Loading / saving
	// ---------------------------------------------------------------------------------------

	public static DroConfig get() {
		DroConfig cfg = instance;
		if (cfg == null) {
			cfg = load();
			instance = cfg;
		}
		return cfg;
	}

	public static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	public static synchronized DroConfig load() {
		Path path = path();
		adoptOldFile(path);
		DroConfig cfg = null;
		boolean unread = false;

		if (Files.isRegularFile(path)) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				JsonObject json = GSON.fromJson(reader, JsonObject.class);
				if (json != null) {
					warnIfLegacy(json, path);
					cfg = GSON.fromJson(json, DroConfig.class);
				}
			} catch (IOException | JsonIOException e) {
				// The file was never read, so nothing is known about what is in it. Rewriting it with
				// defaults here would destroy a perfectly good config over a locked file or a bad
				// sector. Malformed JSON is a different matter and is still reset below.
				unread = true;
				LOGGER.error("Could not read {}; running on defaults and leaving the file untouched", path, e);
			} catch (Exception e) {
				LOGGER.error("Failed to read {}, falling back to defaults", path, e);
			}
		}

		if (cfg == null) {
			cfg = new DroConfig();
		}

		cfg.sanitise();
		instance = cfg;
		if (!unread) cfg.save();
		return cfg;
	}

	/**
	 * The sections were renamed, and Gson answers a renamed key by quietly using the default. That
	 * would throw away hand-tuned values without saying so, so an old file is copied aside first and
	 * the fact is logged. Nothing is auto-translated: the shapes differ enough that a wrong guess
	 * would be worse than a default the reader can see and change.
	 */
	private static void warnIfLegacy(JsonObject json, Path path) {
		boolean legacy = json.has("blockModelCache")
				|| json.has("itemModelCache")
				|| json.has("lightCache")
				|| json.has("fallback");
		if (!legacy) return;

		Path backup = path.resolveSibling(FILE_NAME + ".bak");
		try {
			Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
			LOGGER.warn(
					"{} uses the old section layout. It has been copied to {}; settings whose names still exist"
							+ " were kept, the removed ones are ignored and the file is rewritten without them.",
					path.getFileName(),
					backup.getFileName());
		} catch (IOException e) {
			LOGGER.warn("{} uses the old section layout and could not be backed up", path, e);
		}
	}

	/**
	 * The mod used to be called kfc-display-render-opti and kept its settings under that name. If the new
	 * file is not there yet and the old one is, copy it across; the old file is left where it is.
	 */
	private static void adoptOldFile(Path path) {
		Path old = path.resolveSibling(OLD_FILE_NAME);
		if (Files.exists(path) || !Files.isRegularFile(old)) return;
		try {
			Files.copy(old, path);
			LOGGER.info("Copied settings from {} to {}", old.getFileName(), path.getFileName());
		} catch (IOException e) {
			LOGGER.warn("Could not copy settings from {}", old, e);
		}
	}

	public synchronized void save() {
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			LOGGER.error("Failed to write {}", path, e);
		}
	}

	/** Replaces null sections (produced by a hand-edited file) and clamps out-of-range numbers. */
	private void sanitise() {
		if (instancing == null) instancing = new Instancing();
		if (light == null) light = new Light();
		if (culling == null) culling = new Culling();
		if (debug == null) debug = new Debug();

		culling.margin = clamp(culling.margin, 64.0F);
		culling.blockBaseRadius = clamp(culling.blockBaseRadius, 64.0F);
		culling.itemBaseRadius = clamp(culling.itemBaseRadius, 64.0F);
		culling.textBaseRadius = clamp(culling.textBaseRadius, 64.0F);
		culling.radiusShrinkPerTick = clamp(culling.radiusShrinkPerTick, 1.0F);

		if (animatedTextures == null) animatedTextures = AnimatedTexturePolicy.AUTO;
		light.cacheEntries = Math.max(64, light.cacheEntries);

		instancing.maxMeshes = Math.max(16, instancing.maxMeshes);
		instancing.maxVerticesPerMesh = Math.max(256, instancing.maxVerticesPerMesh);
	}

	/** Clamps into [0, max]. Every setting here is a distance or a rate, so the floor is always zero. */
	private static float clamp(float value, float max) {
		if (Float.isNaN(value)) return 0.0F;
		return Math.min(max, Math.max(0.0F, value));
	}

	// Convenience predicates used on the hot path.

	public boolean cullingActive() {
		return enabled && culling.enabled;
	}

	public boolean lightCacheActive() {
		return enabled && light.enabled;
	}

	public boolean instancingActive() {
		return enabled && instancing.enabled;
	}
}
