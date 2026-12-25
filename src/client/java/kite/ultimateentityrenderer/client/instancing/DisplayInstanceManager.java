package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
//? if >=26.3 {
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?} else if >=1.21.11 {
/*import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?} else if >=1.21.6 {
/*import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.textures.GpuTextureView;
*///?} else if >=1.21.5 {
/*import com.mojang.blaze3d.systems.RenderPass;
*///?}
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroProfiler;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import net.minecraft.client.renderer.texture.TextureHandle;
*///?} else {
import net.minecraft.client.renderer.texture.AbstractTexture;
//?}
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Collects one instance per visible display while the level's entities are submitted, then issues one
 * draw per mesh per layer into the world's own render pass once the vanilla solid features are done.
 *
 * <p>Everything goes through the render pass API, never raw GL, so the same code serves the OpenGL
 * and Vulkan backends and does not disturb state that other renderers (Sodium) track for themselves.
 * Projection, fog and lighting come from the uniform blocks the pass already has bound.
 *
 * <p>The instance matrix is the {@code PoseStack} entry the renderer was handed. By the time a
 * display renderer's {@code submitInner} runs, the billboard rotation and the interpolated
 * transformation are already on the stack, so it is exactly the camera-relative model matrix.
 */
public final class DisplayInstanceManager {
	private final DisplayMeshCache cache = new DisplayMeshCache();
	/** Meshes that received an instance this frame; only these need resetting on the next one. */
	private final List<DisplayMesh> active = new ArrayList<>();
	/** One entry per pooled mesh that received an instance this frame. */
	private final List<DrawItem> drawItems = new ArrayList<>();
	private final InstancedMeshPool meshPool = new InstancedMeshPool();

	/** A pooled mesh that received an instance this frame, with the layer it is drawn as. Reused across frames. */
	private static final class DrawItem {
		RenderLayerInfo info;
		InstancedMesh mesh;
		RenderCompat.PipelineHandle pipeline;
		boolean sorted;
		RenderCompat.PipelineHandle[] oit;
	}

	private final SortedDraws sortedDraws = new SortedDraws();
	private final TextBatches textBatches = new TextBatches();
	/** The draw of each batch of this frame's unsorted lone texts, reused across frames. */
	private final List<DrawItem> batchItems = new ArrayList<>();
	private int batchCount;
	/** Index of the sorted records in this frame's upload, or -1 when there is nothing to draw sorted. */
	private int sortedSlice = -1;
	//? if <26.2 && >=1.21.6 {
	/*private com.mojang.blaze3d.buffers.GpuBuffer sortedBuffer;
	*///?} else if <1.21.6 {
	/*private ByteBuffer sortedBuffer;
	*///?}

	/** {@link #drawItems} never shrinks; this is how many of its entries belong to the current frame. */
	private int drawItemCount;

	// Scratch for drawAll, kept between frames so a frame allocates none of it.
	private final List<ByteBuffer> uploadData = new ArrayList<>();
	private DrawItem[] ready = new DrawItem[64];
	private GpuTextureView[] readyViews = new GpuTextureView[64];
	private GpuSampler[] readySamplers = new GpuSampler[64];
	private long[] drawKeys = new long[64];
	private final DrawOrder.Ids pipelineIds = new DrawOrder.Ids();
	private final DrawOrder.Ids textureIds = new DrawOrder.Ids();

	private boolean collecting;
	private int instancesThisFrame;
	/** The submit order of the model being recorded; opaque draws of a lower order are issued first. */
	int layerOrder;

	private long beginFrameCalls;
	private long drawAllCalls;
	private String lastDrawExit = "-";
	private int submittedLastFrame;
	private int drawnLastFrame;
	private int drawCallsLastFrame;

	public DisplayMeshCache cache() {
		return cache;
	}

	public InstancedMeshPool meshPool() {
		return meshPool;
	}

	/** True once {@link #beginFrame()} has run, i.e. the extraction hook is firing. */
	public boolean hasStarted() {
		return beginFrameCalls > 0;
	}

	public long beginFrameCalls() {
		return beginFrameCalls;
	}

	public long drawAllCalls() {
		return drawAllCalls;
	}

	public String lastDrawExit() {
		return lastDrawExit;
	}

	public int submittedLastFrame() {
		return submittedLastFrame;
	}

	/** Instances actually issued in the frame just drawn; compared with submitted, it shows where displays go missing. */
	public int drawnLastFrame() {
		return drawnLastFrame;
	}

	/** Draw calls issued last frame. The ratio against instances is the batching win. */
	public int drawCallsLastFrame() {
		return drawCallsLastFrame;
	}

	// ------------------------------------------------------------------ frame lifecycle

	/** Meshes drawn from parked sections last frame: drawn, though not in {@link #drawItems}. */
	private int parkedMeshes;

	/**
	 * Called before the level's entities are submitted. Submission happens ahead of the frame graph,
	 * so this cannot wait for the render pass: anything earlier than the first submit would do, and
	 * the end of extraction is the first place that is guaranteed to be after last frame's draw.
	 */
	public void beginFrame() {
		beginFrameCalls++;
		earlyPass = false;
		earlyDrawn = false;

		if (stalePipelines) {
			stalePipelines = false;
			DisplayPipelines.INSTANCE.forgetCompiled();
			cache.requestClear();
		}

		// Budgeted against the pool rather than the key count: one DisplayMesh can hold several
		// pooled meshes, and the pool is what owns the GPU buffers.
		// Only what last frame did not draw counts: a scene showing more distinct meshes than the limit would
		// otherwise be wiped and captured again every frame.
		if (meshPool.size() - drawItemCount - parkedMeshes >= DroConfig.get().instancing.maxMeshes) {
			cache.requestClear();
		}
		parkedMeshes = 0;

		boolean wiped = cache.beginFrame(active);
		cache.beginFrameCounters();
		active.clear();

		// Reset here rather than from DisplayMesh: a pooled mesh is shared, and clearing it through
		// whichever display happens to reach it first would drop instances the others had written.
		for (int i = 0; i < drawItemCount; i++) {
			DrawItem item = drawItems.get(i);
			item.mesh.beginFrame();
			// Dropped so a wiped pool's meshes are not kept alive by the reused entries.
			item.info = null;
			item.mesh = null;
			item.pipeline = null;
		}
		drawItemCount = 0;

		// Only once both lists are empty, so nothing is still pointing at what this closes.
		if (wiped) {
			meshPool.clear();
			// The plans point at meshes the wipe just closed.
			//? if >=1.21.9 {
			EntityModelInstancing.clear();
			//?}
		}
		if (cache.takeEvicted() && !wiped) {
			// The plans may point at meshes the eviction closed.
			//? if >=1.21.9 {
			EntityModelInstancing.clear();
			//?} else {
			/*PartModelInstancing.clear();
			*///?}
		}
		//? if >=1.21.9 {
		EntityModelInstancing.beginFrame();
		//?}

		instancesThisFrame = 0;
		collecting = true;
		sortedDraws.clear();
		sortedSlice = -1;
	}

	/** {@link #submitKnown} results. */
	public static final int KNOWN_INSTANCED = 1;
	public static final int KNOWN_DECLINED = 0;
	public static final int KNOWN_UNBUILT = -1;

	/**
	 * The fast path for a key whose mesh has already been decided: records the instance, or the fallback,
	 * exactly as {@link #submit} would, without the caller having to build a capture for a mesh that
	 * will not be captured again. A key not seen yet (or one still waiting, such as a head whose skin
	 * has not arrived) answers {@link #KNOWN_UNBUILT}, and the caller goes on to {@link #submit}.
	 *
	 * @param backgroundTint the tint for a text background layer; the other layers take {@code tintArgb}
	 */
	public int submitKnown(
			DisplayMeshKey key, PoseStack.Pose entry, int light, int overlay, int tintArgb, int backgroundTint) {
		if (!collecting) {
			cache.countSkip("not collecting (drawn outside the level pass)");
			return KNOWN_DECLINED;
		}

		long profileStart = DroProfiler.begin();
		try {
			DisplayMesh mesh = cache.known(key);
			if (mesh == null) return KNOWN_UNBUILT;
			if (!mesh.isSupported()) {
				cache.countFallback(key);
				return KNOWN_DECLINED;
			}
			emit(mesh, entry, light, overlay, tintArgb, backgroundTint);
			return KNOWN_INSTANCED;
		} finally {
			DroProfiler.end(DroProfiler.Section.SUBMIT, profileStart);
		}
	}

	public boolean submit(
			DisplayMeshKey key,
			DisplayMeshCache.Capture capture,
			PoseStack.Pose entry,
			int light,
			int overlay,
			int tintArgb) {
		return submit(key, capture, null, null, entry, light, overlay, tintArgb, tintArgb);
	}

	/**
	 * @param backgroundTint the tint for a text background layer. Text needs two: its glyphs and its
	 *                       background quad live on different layers and are tinted independently, by
	 *                       opacity and by background colour, both interpolated per frame and so not
	 *                       baked into the mesh.
	 */
	public boolean submit(
			DisplayMeshKey key,
			DisplayMeshCache.Capture capture,
			DisplayMeshCache.ColorNormalizer normalizer,
			DisplayMesh.LayerFilter layerFilter,
			PoseStack.Pose entry,
			int light,
			int overlay,
			int tintArgb,
			int backgroundTint) {
		if (!collecting) {
			cache.countSkip("not collecting (drawn outside the level pass)");
			return false;
		}

		long profileStart = DroProfiler.begin();
		try {
			DisplayMesh mesh = cache.get(key, capture, normalizer, layerFilter);
			if (mesh == null) {
				// Counted here rather than at build time so the number reflects what is on screen now.
				cache.countFallback(key);
				return false;
			}

			emit(mesh, entry, light, overlay, tintArgb, backgroundTint);
			return true;
		} finally {
			DroProfiler.end(DroProfiler.Section.SUBMIT, profileStart);
		}
	}

	/**
	 * Records one instance of a mesh the caller already holds, for callers that resolve meshes
	 * themselves (a model's parts, resolved once per model). The mesh must come from this manager's
	 * cache and must be supported.
	 */
	public void submitMesh(DisplayMesh mesh, PoseStack.Pose entry, int light, int overlay, int tintArgb) {
		if (!collecting) return;
		long profileStart = DroProfiler.begin();
		try {
			emit(mesh, entry, light, overlay, tintArgb, tintArgb);
		} finally {
			DroProfiler.end(DroProfiler.Section.SUBMIT, profileStart);
		}
	}

	/** True between {@link #beginFrame()} and the draw, when instances can be recorded. */
	public boolean isCollecting() {
		return collecting;
	}

	private void emit(DisplayMesh mesh, PoseStack.Pose entry, int light, int overlay, int tintArgb, int backgroundTint) {
		//? if >=1.21 {
		if (StaticDisplays.recording()) {
			StaticDisplays.record(mesh, entry, light, overlay, tintArgb, backgroundTint);
		}
		//?}
		emitLayers(mesh, entry, null, 0, 0.0F, 0.0F, 0.0F, light, overlay, tintArgb, backgroundTint);
	}

	//? if >=26.2 {
	/** A mesh drawn from a parked section this frame: in use, so neither evicted nor left unticked. */
	void keep(DisplayMesh mesh) {
		mesh.markSpritesActive();
		if (mesh.markActive()) {
			active.add(mesh);
			parkedMeshes += mesh.layerCount();
		}
	}
	//?}

	//? if >=1.21 {
	/**
	 * Writes again what {@link StaticDisplays} kept for a display. The records hold the pose with the entity's own
	 * offset taken out; the offset from this frame's camera goes back in.
	 */
	void emitStatic(StaticDisplays.Entry entry, double camX, double camY, double camZ) {
		float rx = (float) (entry.x - camX);
		float ry = (float) (entry.y - camY);
		float rz = (float) (entry.z - camZ);
		for (int i = 0; i < entry.count; i++) {
			int at = i * 4;
			emitLayers(entry.meshes[i], null, entry.floats, i * 25, rx, ry, rz,
					entry.ints[at], entry.ints[at + 1], entry.ints[at + 2], entry.ints[at + 3]);
		}
	}
	//?}

	/** The pose is {@code entry}, or when that is null the recorded floats at {@code raw[base]} moved by the offset. */
	private void emitLayers(
			DisplayMesh mesh, PoseStack.Pose entry, float[] raw, int base, float rx, float ry, float rz,
			int light, int overlay, int tintArgb, int backgroundTint) {
		// Before anything can decide not to draw it. A frozen texture is the failure mode here, and
		// it comes from the sprite going unmarked, not from the geometry.
		mesh.markSpritesActive();

		mesh.upload(meshPool);
		if (mesh.markActive()) active.add(mesh);

		for (int layer = 0; layer < mesh.layerCount(); layer++) {
			RenderLayerInfo info = mesh.layerInfo(layer);

			// The draw list is keyed on the pooled mesh, not on the display: several displays can be
			// writing into the same one, and it must be drawn exactly once however many do.
			InstancedMesh shared = mesh.instancedMesh(layer);
			boolean first = shared != null && shared.markActive();
			if (first || layerOrder > shared.layerOrder) shared.layerOrder = layerOrder;
			if (first) {
				if (drawItemCount == drawItems.size()) drawItems.add(new DrawItem());
				DrawItem item = drawItems.get(drawItemCount++);
				item.info = info;
				item.mesh = shared;
				item.pipeline = mesh.layerPipeline(layer);
				item.sorted = mesh.layerSorted(layer);
				item.oit = mesh.layerOitPipelines(layer);
			}

			int offset = shared.nextInstance();
			int tint = info.background() ? backgroundTint : tintArgb;
			if (raw == null) {
				writeInstance(shared.staging(), offset, entry, light, overlay, tint);
			} else {
				writeRecorded(shared.staging(), offset, raw, base, rx, ry, rz, light, overlay, tint);
			}
		}

		instancesThisFrame += mesh.layerCount();
	}

	/** {@link #writeInstance} for a pose kept as floats (see {@link StaticDisplays}); the translation gets the offset added. */
	static void writeRecorded(
			ByteBuffer b, int at, float[] f, int o, float rx, float ry, float rz, int light, int overlay, int tintArgb) {
		for (int i = 0; i < 12; i++) b.putFloat(at + i * 4, f[o + i]);
		b.putFloat(at + 48, rx + f[o + 12]);
		b.putFloat(at + 52, ry + f[o + 13]);
		b.putFloat(at + 56, rz + f[o + 14]);
		b.putFloat(at + 60, f[o + 15]);
		for (int i = 16; i < 25; i++) b.putFloat(at + i * 4, f[o + i]);
		b.putShort(at + 100, (short) light);
		b.putShort(at + 102, (short) (light >>> 16));
		b.putShort(at + 104, (short) overlay);
		b.putShort(at + 106, (short) (overlay >>> 16));
		b.put(at + 108, (byte) (tintArgb >> 16));
		b.put(at + 109, (byte) (tintArgb >> 8));
		b.put(at + 110, (byte) tintArgb);
		b.put(at + 111, (byte) (tintArgb >>> 24));
	}

	/**
	 * Writes one instance with absolute puts into the native-order staging buffer. Runs once per layer per
	 * display per frame. Not {@code MemoryUtil.memPut*}: where LWJGL is backed by FFM (26.1.x) each of those
	 * is a caller-sensitive {@code reinterpret}, and in runs where the JIT did not inline it 8000 instances
	 * took 60 ms a frame. Layout: {@link DisplayVertexFormat#INSTANCE}.
	 */
	private static void writeInstance(ByteBuffer b, int at, PoseStack.Pose entry, int light, int overlay, int tintArgb) {
		Matrix4f pose = entry.pose();
		Matrix3f normal = entry.normal();

		b.putFloat(at, pose.m00());
		b.putFloat(at + 4, pose.m01());
		b.putFloat(at + 8, pose.m02());
		b.putFloat(at + 12, pose.m03());
		b.putFloat(at + 16, pose.m10());
		b.putFloat(at + 20, pose.m11());
		b.putFloat(at + 24, pose.m12());
		b.putFloat(at + 28, pose.m13());
		b.putFloat(at + 32, pose.m20());
		b.putFloat(at + 36, pose.m21());
		b.putFloat(at + 40, pose.m22());
		b.putFloat(at + 44, pose.m23());
		b.putFloat(at + 48, pose.m30());
		b.putFloat(at + 52, pose.m31());
		b.putFloat(at + 56, pose.m32());
		b.putFloat(at + 60, pose.m33());

		b.putFloat(at + 64, normal.m00());
		b.putFloat(at + 68, normal.m01());
		b.putFloat(at + 72, normal.m02());
		b.putFloat(at + 76, normal.m10());
		b.putFloat(at + 80, normal.m11());
		b.putFloat(at + 84, normal.m12());
		b.putFloat(at + 88, normal.m20());
		b.putFloat(at + 92, normal.m21());
		b.putFloat(at + 96, normal.m22());

		b.putShort(at + 100, (short) light);
		b.putShort(at + 102, (short) (light >>> 16));
		b.putShort(at + 104, (short) overlay);
		b.putShort(at + 106, (short) (overlay >>> 16));

		// Read by the vertex stage as RGBA.
		b.put(at + 108, (byte) (tintArgb >> 16));
		b.put(at + 109, (byte) (tintArgb >> 8));
		b.put(at + 110, (byte) tintArgb);
		b.put(at + 111, (byte) (tintArgb >>> 24));
	}
	// ------------------------------------------------------------------ drawing

	/**
	 * Opaque first, then blended, then layers that ignore depth: blended geometry blends against what
	 * is already down, and the depth-less layers can only be placed by being drawn last.
	 */
	private static int phaseOf(RenderLayerInfo info) {
		if (!info.depthTest()) return DrawOrder.PHASE_NO_DEPTH_TEST;
		return info.blends() ? DrawOrder.PHASE_BLENDED : DrawOrder.PHASE_OPAQUE;
	}

	/**
	 * Draws everything collected this frame into {@code pass}, which is the world's solid pass: the
	 * right targets are attached and the projection, fog and lighting blocks are already bound.
	 */
	public void drawAll(RenderPass pass) {
		drawAllCalls++;
		long profileStart = DroProfiler.begin();
		try {
			drawAllProfiled(pass);
		} finally {
			DroProfiler.end(DroProfiler.Section.GPU_DRAW, profileStart);
		}
	}

	/** Set by a draw that met a pipeline the device had already deleted; the next frame rebuilds the meshes. */
	private boolean stalePipelines;

	// 1.21.9 - 1.21.11 draw in two parts, one on each side of vanilla's translucent features: set for the call
	// that draws the first, and once it has.
	boolean earlyPass;
	private boolean earlyDrawn;

	/**
	 * What can go before vanilla's translucent geometry, which then blends over it: depth writers (text too, which
	 * vanilla draws before its translucent items) but for armour and eyes, which vanilla submits in a later order than bodies, after the name tags.
	 */
	private static boolean drawsEarly(RenderLayerInfo info) {
		return info.depthTest() && info.writeDepth() && !info.liesOverBody();
	}

	// What prepare() worked out, used by the draw that follows it in the same frame.
	private boolean prepared;
	private int preparedCount;
	private int preparedMaxIndexCount;
	private GpuTextureView preparedLightmap;
	private GpuTextureView preparedOverlay;
	private GpuSampler preparedClamp;
	private RenderCompat.InstanceSet preparedSet;
	private Object preparedTransforms;

	/**
	 * Everything before the draw that must not happen inside a render pass: picking the meshes that have
	 * instances and uploading their records. The versions that upload into a buffer of their own (the
	 * uniform-block path) write to it with a command the encoder refuses while a pass is open, so their hooks
	 * call this before opening the pass; the others let {@link #drawAll} call it.
	 */
	public void prepare() {
		if (earlyDrawn) return; // the second part draws what the first one prepared
		prepared = false;
		if (!collecting) {
			lastDrawExit = "not-collecting";
			return;
		}
		collecting = false;

		submittedLastFrame = instancesThisFrame;
		drawnLastFrame = 0;
		drawCallsLastFrame = 0;

		if (ready.length < drawItemCount) {
			int capacity = Math.max(drawItemCount, ready.length * 2);
			ready = new DrawItem[capacity];
			readyViews = new GpuTextureView[capacity];
			readySamplers = new GpuSampler[capacity];
			drawKeys = new long[capacity];
		}

		int readyCount = 0;
		int maxIndexCount = 0;
		uploadData.clear();
		textBatches.beginFrame();
		batchCount = 0;
		RenderCompat.forgetGlint();
		//? if >=26.2 {
		textStage = !Minecraft.getInstance().options.improvedTransparency().get();
		textsWaiting = false;
		//?}
		for (int i = 0; i < drawItemCount; i++) {
			DrawItem item = drawItems.get(i);
			if (item.mesh.instanceCount() == 0) continue;
			RenderCompat.prepareGlint(item.info);
			boolean sorted = item.sorted;
			//? if >=26.2 {
			// Without Improved Transparency these wait for vanilla's text stage instead, see drawTexts.
			if (textStage && inTextStage(item.info)) sorted = false;
			//?}
			if (sorted) {
				maxIndexCount = Math.max(maxIndexCount, item.mesh.indexCount());
				sortedDraws.add(item.info, item.mesh, item.pipeline, item.oit);
				continue;
			}
			if (item.mesh.instanceCount() == 1 && TextBatches.fits(item.info, item.mesh)) {
				batch(item);
				continue;
			}
			ready[readyCount++] = item;
			maxIndexCount = Math.max(maxIndexCount, item.mesh.indexCount());
		}
		for (int i = 0; i < batchCount; i++) {
			DrawItem item = batchItems.get(i);
			ready[readyCount++] = item;
			maxIndexCount = Math.max(maxIndexCount, item.mesh.indexCount());
		}
		//? if <26.2 {
		/*// Glyphs after every background, as vanilla: a faded glyph drawn first would leave a hole in its own.
		java.util.Arrays.sort(ready, 0, readyCount, java.util.Comparator.comparing(
				(DrawItem item) -> item.info.isTextLayer() && !item.info.background()));
		*///?}
		for (int i = 0; i < readyCount; i++) uploadData.add(ready[i].mesh.instanceBytes());
		boolean nothing = readyCount == 0 && sortedDraws.isEmpty();
		//? if >=26.2 {
		for (ParkedDisplays.Bucket bucket : ParkedDisplays.visible()) {
			for (ParkedDisplays.Draw draw : bucket.draws) {
				nothing = false;
				maxIndexCount = Math.max(maxIndexCount, draw.display.instancedMesh(draw.layer).indexCount());
			}
		}
		//?}
		if (nothing) {
			lastDrawExit = "nothing";
			return;
		}

		Minecraft client = Minecraft.getInstance();
		GpuTextureView lightmap = RenderCompat.lightmapView(client);
		GpuTextureView overlay = RenderCompat.overlayView(client);
		if (lightmap == null || overlay == null) {
			lastDrawExit = "no-lightmap";
			return;
		}
		lastDrawExit = "ok";

		//? if >=1.21.11 {
		GpuSampler clamp = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		//?} else {
		/*GpuSampler clamp = null;
		*///?}

		//? if >=26.2 {
		if (!sortedDraws.isEmpty()) {
			sortedSlice = uploadData.size();
			uploadData.add(sortedDraws.sort(textBatches));
		}
		//?} else if >=26.1 {
		/*if (!sortedDraws.isEmpty()) {
			sortedSlice = 0;
			sortedBuffer = RenderCompat.uploadBlocks(sortedDraws.sort(textBatches));
		}
		*///?} else if >=1.21.6 {
		/*if (!sortedDraws.isEmpty()) {
			sortedSlice = 0;
			sortedBuffer = RenderCompat.uploadBlocks(sortedDraws.sort(textBatches));
		}
		*///?} else {
		/*if (!sortedDraws.isEmpty()) {
			sortedSlice = 0;
			sortedBuffer = sortedDraws.sort(textBatches);
		}
		*///?}
		textBatches.upload();
		// One upload for every mesh; each gets a slice of this frame's transient memory.
		preparedSet = RenderCompat.uploadInstances(uploadData);
		preparedCount = readyCount;
		preparedMaxIndexCount = maxIndexCount;
		preparedLightmap = lightmap;
		preparedOverlay = overlay;
		preparedClamp = clamp;
		preparedTransforms = RenderCompat.writeTransforms();
		//? if >=26.2 {
		parkedTransforms = ParkedDisplays.transforms(StaticDisplays.cameraX(), StaticDisplays.cameraY(), StaticDisplays.cameraZ());
		//?}
		prepared = true;
	}

	/** Appends a lone text to the batch of its pipeline, texture and submit order, opening one when there is none with room. */
	private void batch(DrawItem item) {
		for (int i = batchCount - 1; i >= 0; i--) {
			DrawItem into = batchItems.get(i);
			if (into.pipeline == item.pipeline && into.mesh.layerOrder == item.mesh.layerOrder
					&& (!item.info.hasTexture() || into.info.textureId().equals(item.info.textureId()))
					&& TextBatches.room(into.mesh, item.mesh)) {
				textBatches.append(into.mesh, item.mesh, 0, false);
				return;
			}
		}
		if (batchCount == batchItems.size()) batchItems.add(new DrawItem());
		DrawItem into = batchItems.get(batchCount++);
		into.info = item.info;
		into.pipeline = item.pipeline;
		into.mesh = textBatches.open(item.mesh.layerOrder);
		textBatches.append(into.mesh, item.mesh, 0, false);
	}

	private void drawAllProfiled(RenderPass pass) {
		if (!prepared) prepare();
		if (!prepared) return;
		boolean early = earlyPass;
		prepared = early;
		int readyCount = preparedCount;
		int maxIndexCount = preparedMaxIndexCount;
		GpuTextureView lightmap = preparedLightmap;
		GpuTextureView overlay = preparedOverlay;
		GpuSampler clamp = preparedClamp;
		RenderCompat.InstanceSet instanceSet = preparedSet;


		//? if >=1.21.6 {
		pass.pushDebugGroup(() -> "Display instancing");
		//?}
		// Every mesh made sure the shared quad index buffer was big enough when it was uploaded.
		RenderCompat.beginDraw(pass, preparedTransforms, overlay, lightmap, clamp, maxIndexCount);

		pipelineIds.clear();
		textureIds.clear();

		// Opaque geometry does not depend on draw order, so it is grouped by pipeline and then texture:
		// every setPipeline makes the pass resend all of its uniforms, which is the expensive part of
		// a draw here. Blended and depth-less layers keep their submission order, which is what places
		// them. DrawOrder turns all of that into one sortable number per draw.
		int drawCount = 0;
		for (int i = 0; i < readyCount; i++) {
			// A reload deleted this pipeline after the mesh was built: setting it would crash some drivers.
			// Skip it now; the next frame forgets the handles and rebuilds the meshes (see beginFrame).
			if (ready[i].pipeline.isClosed()) {
				stalePipelines = true;
				continue;
			}
			RenderLayerInfo info = ready[i].info;
			if ((early || earlyDrawn) && drawsEarly(info) != early) continue;
			//? if >=26.2 {
			if (textStage && inTextStage(info)) {
				textsWaiting = true;
				continue;
			}
			//?}

			// The sampler is declared by every pipeline, so an untextured layer binds a stand-in.
			GpuTextureView view = lightmap;
			GpuSampler sampler = clamp;
			if (info.hasTexture()) {
				// A layer that wants a texture it has not got yet is skipped this frame.
				//? if >=26.4 {
				/*TextureHandle texture = info.resolveTexture();
				*///?} else {
				AbstractTexture texture = info.resolveTexture();
				//?}
				if (texture == null) continue;
				try {
					view = RenderCompat.viewOf(texture);
					sampler = info.samplerFor(texture);
				} catch (IllegalStateException notInitialised) {
					continue;
				}
			}
			readyViews[i] = view;
			readySamplers[i] = sampler;

			drawKeys[drawCount++] = DrawOrder.key(
					phaseOf(info), ready[i].mesh.layerOrder, pipelineIds.idOf(ready[i].pipeline), textureIds.idOf(view), i);
		}
		DrawOrder.sort(drawKeys, drawCount);

		// What the pass currently has bound, so a repeat of it is not sent again.
		RenderCompat.PipelineHandle boundPipeline = null;
		GpuTextureView boundView = null;
		GpuSampler boundSampler = null;

		for (int d = 0; d < drawCount; d++) {
			int i = DrawOrder.indexOf(drawKeys[d]);
			DrawItem item = ready[i];

			if (item.pipeline != boundPipeline) {
				item.pipeline.bind(pass);
				boundPipeline = item.pipeline;
			}
			// A new pipeline re-applies the stored uniforms, Sampler0 included, so only a different
			// texture needs setting.
			if (readyViews[i] != boundView || readySamplers[i] != boundSampler) {
				RenderCompat.bindTexture(pass, "Sampler0", readyViews[i], readySamplers[i]);
				boundView = readyViews[i];
				boundSampler = readySamplers[i];
			}

			RenderCompat.applyGlint(pass, item.info);
			RenderCompat.drawMesh(pass, instanceSet, i, item.mesh);

			// Counted in instances, not draw calls: several displays sharing one mesh collapse
			// into a single instanced draw, so counting calls would always look like a shortfall.
			drawnLastFrame += item.mesh.instanceCount() * item.mesh.members;
			drawCallsLastFrame++;
		}

		//? if >=26.2 {
		drawParked(pass);
		//?}

		earlyDrawn = early;
		if (early) {
			RenderCompat.endDraw(pass);
			//? if >=1.21.6 {
			pass.popDebugGroup();
			//?}
			return;
		}

		// The views belong to textures that can be closed; do not hold them between frames.
		java.util.Arrays.fill(readyViews, 0, readyCount, null);
		java.util.Arrays.fill(readySamplers, 0, readyCount, null);
		//? if >=26.2 {
		if (!textsWaiting) java.util.Arrays.fill(ready, 0, readyCount, null);
		//?} else {
		/*java.util.Arrays.fill(ready, 0, readyCount, null);
		*///?}

		RenderCompat.endDraw(pass);
		//? if >=1.21.6 {
		pass.popDebugGroup();
		//?}

		//? if <26.1 {
		/*// Before 26.1 the opaque draw already runs after vanilla's translucent features, or before the translucent
		// terrain, so the sorted instances follow in the same pass.
		// ponytail: into the main target even under Fabulous graphics.
		if (sortedSlice >= 0) {
			drawTranslucent(pass, -1, info -> true);
			finishSorted();
		}
		*///?}
	}

	//? if >=26.2 {
	//? if >=26.3 {
	private com.mojang.renderpearl.api.buffers.GpuBufferSlice[] parkedTransforms;
	//?} else {
	/*private com.mojang.blaze3d.buffers.GpuBufferSlice[] parkedTransforms;
	*///?}

	private boolean textStage;
	private boolean textsWaiting;

	private static boolean inTextStage(RenderLayerInfo info) {
		return info.isTextLayer() && info.depthTest();
	}

	/**
	 * The depth-tested text, where vanilla draws it: before every translucent block and item display, whatever
	 * their distance, and writing depth. So what is behind a text is hidden by it and what is in front blends over.
	 */
	public void drawTexts(RenderPass pass) {
		if (!textsWaiting) return;
		textsWaiting = false;
		long profileStart = DroProfiler.begin();
		pass.pushDebugGroup(() -> "Display instancing, text");
		com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
		RenderCompat.beginDraw(pass, preparedTransforms, preparedOverlay, preparedLightmap, preparedClamp, preparedMaxIndexCount);
		// Backgrounds first, as vanilla: a faded glyph drawn before its background would leave a hole in it.
		for (int phase = 0; phase < 2; phase++) {
			for (int i = 0; i < preparedCount; i++) {
				DrawItem item = ready[i];
				if (!inTextStage(item.info) || item.info.background() != (phase == 0)) continue;
				if (item.pipeline.isClosed()) {
					stalePipelines = true;
					continue;
				}
				GpuTextureView view = preparedLightmap;
				GpuSampler sampler = preparedClamp;
				if (item.info.hasTexture()) {
					var texture = item.info.resolveTexture();
					if (texture == null) continue;
					try {
						view = RenderCompat.viewOf(texture);
						sampler = item.info.samplerFor(texture);
					} catch (IllegalStateException notInitialised) {
						continue;
					}
				}
				item.pipeline.bind(pass);
				RenderCompat.bindTexture(pass, "Sampler0", view, sampler);
				RenderCompat.drawMesh(pass, preparedSet, i, item.mesh);
				drawnLastFrame += item.mesh.instanceCount() * item.mesh.members;
				drawCallsLastFrame++;
			}
		}
		java.util.Arrays.fill(ready, 0, preparedCount, null);
		RenderCompat.endDraw(pass);
		pass.popDebugGroup();
		DroProfiler.end(DroProfiler.Section.GPU_DRAW, profileStart);
	}

	/** The parked sections: their records are already on the GPU, only the offset changes per section. */
	private void drawParked(RenderPass pass) {
		List<ParkedDisplays.Bucket> buckets = ParkedDisplays.visible();
		for (int b = 0; b < buckets.size(); b++) {
			pass.setUniform("DynamicTransforms", parkedTransforms[b]);
			for (ParkedDisplays.Draw draw : buckets.get(b).draws) {
				RenderCompat.PipelineHandle pipeline = draw.display.layerPipeline(draw.layer);
				if (pipeline.isClosed()) {
					stalePipelines = true;
					continue;
				}
				RenderLayerInfo info = draw.display.layerInfo(draw.layer);
				if (info.hasTexture()) {
					var texture = info.resolveTexture();
					if (texture == null) continue;
					RenderCompat.bindTexture(pass, "Sampler0", RenderCompat.viewOf(texture), info.samplerFor(texture));
				}
				pipeline.bind(pass);
				InstancedMesh geometry = draw.display.instancedMesh(draw.layer);
				pass.setVertexBuffer(0, geometry.vertexSlice());
				pass.setVertexBuffer(1, draw.buffer.slice());
				pass.drawIndexed(geometry.indexCount(), draw.count, 0, 0, 0);
				drawnLastFrame += draw.count;
				drawCallsLastFrame++;
			}
		}
	}
	//?}

	//? if >=26.3 {
	/** The depth-tested instances are down; see-through text waits for its own pass, which comes last. */
	private boolean awaitingSeeThrough;

	public void drawSorted(RenderPass pass) {
		if (sortedSlice < 0 || awaitingSeeThrough) return;
		drawTranslucent(pass, -1, info -> !info.seeThrough());
		testedDrawn();
	}

	// One of the three Improved Transparency passes; the records stay for the next one.
	public void drawOit(int stage, RenderPass pass) {
		if (sortedSlice < 0 || awaitingSeeThrough) return;
		drawTranslucent(pass, stage, info -> !info.seeThrough());
		// The hand's classic translucent pass comes next and must not find the world's records still pending.
		if (stage == 2) testedDrawn();
	}

	private void testedDrawn() {
		if (sortedDraws.hasSeeThrough()) awaitingSeeThrough = true;
		else finishSorted();
	}

	public boolean hasSeeThrough() {
		return sortedSlice >= 0 && sortedDraws.hasSeeThrough();
	}

	public void drawSeeThrough(RenderPass pass) {
		if (!hasSeeThrough()) return;
		drawTranslucent(pass, -1, info -> info.seeThrough());
		finishSorted();
	}
	//?} else if >=26.1 {
	/*// Each layer names the target vanilla draws it into: the main one, or under Improved Transparency one of
	// its own, composited afterwards. Order only matters within a target.
	public void drawSorted() {
		if (sortedSlice < 0) return;
		for (com.mojang.blaze3d.pipeline.RenderTarget target : sortedDraws.targets()) {
			try (RenderPass pass = RenderCompat.openPass(target)) {
				drawTranslucent(pass, -1, info -> info.layer().outputTarget().getRenderTarget() == target);
			}
		}
		finishSorted();
	}
	*///?}

	private void finishSorted() {
		drawnLastFrame += sortedDraws.instanceCount();
		sortedSlice = -1;
		//? if >=26.3 {
		awaitingSeeThrough = false;
		//?}
		sortedDraws.clear();
	}

	private void drawTranslucent(RenderPass pass, int stage, java.util.function.Predicate<RenderLayerInfo> only) {
		long profileStart = DroProfiler.begin();
		//? if >=1.21.6 {
		pass.pushDebugGroup(() -> "Display instancing, translucent");
		//?}
		//? if >=26.3 {
		// The pass may be one another mod opened (Iris's translucent phase): a draw with a uniform block missing
		// crashes in the driver (NPE in setupDraw, reported with Iris), so bind the vanilla ones ourselves.
		com.mojang.blaze3d.systems.RenderSystem.bindDefaultUniforms(pass);
		//?}
		RenderCompat.beginDraw(pass, preparedTransforms, preparedOverlay, preparedLightmap, preparedClamp, preparedMaxIndexCount);
		//? if >=26.2 {
		int draws = sortedDraws.draw(pass, preparedSet.slices.get(sortedSlice), preparedLightmap, preparedClamp, stage, only);
		//?} else {
		/*int draws = sortedDraws.draw(pass, sortedBuffer, preparedLightmap, preparedClamp, stage, only);
		*///?}
		RenderCompat.endDraw(pass);
		//? if >=1.21.6 {
		pass.popDebugGroup();
		//?}
		if (draws < 0) {
			stalePipelines = true;
		} else if (stage <= 0) {
			drawCallsLastFrame += draws;
		}
		DroProfiler.end(DroProfiler.Section.GPU_DRAW, profileStart);
	}

	public void close() {
		//? if >=1.21.9 {
		EntityModelInstancing.clear();
		//?}
		//? if <1.21.9 {
		/*PartModelInstancing.clear();
		*///?}
		cache.clear();
		meshPool.clear();
		textBatches.close();
		// A reload can land between collecting a frame and drawing it. What was collected points at the meshes
		// just closed and at pipelines the reload recompiled, so that frame draws nothing (vanilla draws any
		// display submitted after this) instead of using deleted GL objects.
		for (int i = 0; i < drawItemCount; i++) {
			DrawItem item = drawItems.get(i);
			item.info = null;
			item.mesh = null;
			item.pipeline = null;
		}
		drawItemCount = 0;
		collecting = false;
		sortedDraws.clear();
		sortedSlice = -1;
	}

	/** Convenience for the common case of a display that needs no colour change. */
	public static final int NO_TINT = 0xFFFFFFFF;
}
//?}
