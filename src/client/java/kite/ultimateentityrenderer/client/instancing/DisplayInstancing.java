package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.compat.IrisCompat;
//? if >=26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
//?} else if >=1.21.5 {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}
//? if >=26.2 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
//?}
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Owns the instancing renderer and decides whether it may run at all.
 *
 * <p>Instanced drawing uses our own shader program, which a shader pack cannot see. Iris renders
 * entities again into its shadow and G-buffer passes, so anything drawn outside its pipeline would
 * be missing from shadows and deferred lighting. When Iris is present we stay on the CPU replay
 * path, which is slower but composes correctly.
 */
public final class DisplayInstancing {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/instancing");

	private static final DisplayInstanceManager MANAGER = new DisplayInstanceManager();
	private static boolean allowed;
	private static boolean glChecked;

	private DisplayInstancing() {
	}

	public static void init() {
		allowed = true;

		// Entities are submitted before the frame graph runs, so collection has to start before that.
		//? if >=26.2 {
		LevelExtractionEvents.END_EXTRACTION.register(context -> beginFrame());
		//?}
		// On 26.1 there is no extraction event: LevelRendererMixin calls beginFrame() instead.

		LOGGER.info("Display instancing enabled (suspended automatically while a shader pack is on).");
	}

	private static boolean shaderPackActive;

	/** Starts collecting for a frame; called before the level's entities are submitted. */
	public static void beginFrame() {
		//? if <1.21.6 {
		/*// The GL 3.3 check needs a current context, which client init does not have yet; the first frame does.
		if (!glChecked) {
			glChecked = true;
			allowed = GlBackend.isSupported();
		}
		*///?}
		// Re-checked every frame: what matters is whether a pack is loaded right now, not
		// whether Iris happens to be installed. Toggling a pack in game takes effect at once.
		shaderPackActive = IrisCompat.isShaderPackInUse();
		//? if <1.21.4 {
		/*EntityItemScope.reset();
		*///?}
		//? if <1.21.9 {
		/*PartModelInstancing.beginFrame();
		*///?}
		if (!shaderPackActive) {
			MANAGER.beginFrame();
			//? if >=1.21 {
			StaticDisplays.flush(MANAGER);
			//?}
		}
		//? if >=26.3 {
		else PackReplay.beginFrame();
		//?}
	}

	static boolean shaderPackActive() {
		return shaderPackActive;
	}

	/**
	 * True when a display should be sent down the instanced path instead of the vanilla renderer.
	 *
	 * <p>Written as a positive condition on purpose. The negated form has to invert four terms at
	 * once, and missing one of them is silent: instancing simply stops, the displays still draw the
	 * vanilla way, and nothing in the logs says so.
	 */
	public static boolean isActive() {
		return allowed
				&& !shaderPackActive
				&& DroConfig.get().instancingActive();
	}

	/** Called by {@code PreparedFrameMixin} with the world's solid pass, once vanilla's solid features are in it. */
	/** The part of the draw that must happen outside a render pass; see {@link DisplayInstanceManager#prepare}. */
	public static void prepare() {
		if (!shaderPackActive) MANAGER.prepare();
	}

	//? if >=1.21.9 && <26.1 {
	/*// Called by FeatureRenderDispatcherAllMixin before each order's models; only the first call finds a frame.
	public static void drawEarly() {
		if (shaderPackActive || !MANAGER.isCollecting()) return;
		MANAGER.earlyPass = true;
		try {
			RenderCompat.drawOnMainTarget();
		} finally {
			MANAGER.earlyPass = false;
		}
	}
	*///?}

	public static void draw(RenderPass pass) {
		if (!shaderPackActive) MANAGER.drawAll(pass);
	}

	//? if >=26.2 {
	/** Called by {@code PreparedFrameMixin} between vanilla's texts and its translucent blocks and items. */
	public static void drawTexts(RenderPass pass) {
		if (!shaderPackActive && !IrisCompat.isShaderPackInUse()) MANAGER.drawTexts(pass);
	}
	//?}

	//? if >=26.3 {
	/** Called by {@code PreparedFrameMixin} once vanilla's translucent features are in the pass. */
	public static void drawTranslucent(RenderPass pass) {
		if (!shaderPackActive && !IrisCompat.isShaderPackInUse()) MANAGER.drawSorted(pass);
	}

	/** Called by {@code PreparedFrameMixin} in each Improved Transparency feature pass. */
	public static void drawOit(int stage, RenderPass pass) {
		if (!shaderPackActive && !IrisCompat.isShaderPackInUse()) MANAGER.drawOit(stage, pass);
	}
	public static boolean hasSeeThrough() {
		return !shaderPackActive && !IrisCompat.isShaderPackInUse() && MANAGER.hasSeeThrough();
	}

	/** Called by {@code PreparedFrameMixin} in vanilla's see-through pass, the last of the world's. */
	public static void drawSeeThrough(RenderPass pass) {
		if (hasSeeThrough()) MANAGER.drawSeeThrough(pass);
	}
	//?} else if >=26.1 {
	/*// Called by PreparedFrameMixin (26.1: LevelRendererMixin) once vanilla's translucent features are drawn.
	public static void drawTranslucent() {
		if (!shaderPackActive) MANAGER.drawSorted();
	}
	*///?}

	/**
	 * Why instancing is or is not running, for the debug HUD. Zero instanced displays has several
	 * possible causes that all look identical from the outside, so name the one that applies.
	 */
	public static String statusText() {
		//? if >=26.3 {
		if (PackReplay.active()) return "shader pack: cached geometry for block/item displays (" + PackReplay.size() + ")";
		//?}
		if (shaderPackActive) return "off (shader pack in use)";
		if (!allowed) return "off";
		if (!DroConfig.get().instancingActive()) return "off (config)";
		if (!MANAGER.hasStarted()) return "off (frame hook never ran)";

		int total = MANAGER.cache().size();
		int rejected = MANAGER.cache().rejectedCount();
		// "builds" must stop climbing once the scene settles. If it keeps rising while nothing
		// moves, a mesh key is failing to match itself and geometry is being rebuilt every frame.
		return String.format(
				"on (meshes %d ok, %d rejected, %d builds)",
				total - rejected, rejected, MANAGER.cache().totalBuilds());
	}

	/** One line per rejection reason; empty when nothing was turned away. */
	public static java.util.List<String> rejectionLines() {
		java.util.List<String> reasons = MANAGER.cache().rejectionLines();
		java.util.List<String> lines = new java.util.ArrayList<>(reasons.size());
		for (String reason : reasons) {
			lines.add("[UER]   not instanced: " + reason);
		}
		return lines;
	}

	public static DisplayInstanceManager manager() {
		return MANAGER;
	}

	/** Meshes hold GL objects tied to the current resource pack, so they go on reload. */
	public static void invalidate() {
		MANAGER.close();
		DisplayPipelines.INSTANCE.forgetCompiled();
		RenderLayerInfo.forgetShaderOverrides();
		AnimatedSpriteScan.forgetTranslucency();
		//? if >=26.3 {
		PackReplay.clear();
		//?}
	}
}
//?}
