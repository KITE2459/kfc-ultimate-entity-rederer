package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A captured display converted into GPU-ready form: one {@link InstancedMesh} per render layer,
 * sharing a single index buffer.
 *
 * <p>Type agnostic on purpose. Block, item and text displays all reach here through the same
 * capture, because {@link kite.ultimateentityrenderer.client.cache.CapturingVertexConsumerProvider} records
 * whatever the vanilla renderer emitted rather than inspecting what it was drawing.
 */
public final class DisplayMesh {
	private final List<Layer> layers;
	private final boolean supported;

	private boolean uploaded;
	private boolean closed;
	/** Set the first time this mesh receives an instance in the current frame. */
	private boolean active;

	/**
	 * Animated sprites sampled by this mesh. Almost always empty; when it is not, they have to be
	 * re-signalled every tick or Sodium stops advancing them and the texture freezes.
	 */
	private final TextureAtlasSprite[] animatedSprites;

	private long lastMarkedTick = Long.MIN_VALUE;

	private DisplayMesh(List<Layer> layers, boolean supported, TextureAtlasSprite[] animatedSprites) {
		this.layers = layers;
		this.supported = supported;
		this.animatedSprites = animatedSprites;
	}

	/** A mesh with no layers: supported, and drawing it draws nothing. */
	public static DisplayMesh empty() {
		return new DisplayMesh(new ArrayList<>(), true, NO_SPRITES);
	}

	/** A placeholder recorded for keys we tried and could not instance. */
	public static DisplayMesh unsupported() {
		return new DisplayMesh(new ArrayList<>(), false, NO_SPRITES);
	}

	private static final TextureAtlasSprite[] NO_SPRITES = new TextureAtlasSprite[0];

	/**
	 * Tells Sodium the animated sprites in this mesh are still on screen.
	 *
	 * <p>Vanilla advances every animated sprite unconditionally, but Sodium makes it on demand: only
	 * sprites marked during the frame move on. Marking normally happens when the renderer reads a
	 * {@code BakedQuad}, and an instanced mesh never touches one, so without this the texture stops
	 * on whichever frame it was captured at.
	 *
	 * <p>Called from the render path but does work only once per client tick, which is the rate
	 * sprite animation runs at anyway.
	 */
	public void markSpritesActive() {
		if (animatedSprites.length == 0) return;

		long tick = kite.ultimateentityrenderer.client.DroStats.tick();
		if (tick == lastMarkedTick) return;
		lastMarkedTick = tick;

		for (TextureAtlasSprite sprite : animatedSprites) {
			kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat.markActive(sprite);
		}
	}

	private static final class Layer {
		final RenderLayerInfo info;
		final int quadCount;
		/** Compiled once at build time; the mesh is dropped on every reload, so it cannot go stale. */
		final RenderCompat.PipelineHandle pipeline;
		/** Half-transparent: its instances are drawn farthest first, after vanilla's translucent features. */
		boolean sorted;
		/** For a sorted layer, the pipelines it is drawn with under Improved Transparency. */
		RenderCompat.PipelineHandle[] oit;
		ByteBuffer staging;
		InstancedMesh mesh;

		Layer(RenderLayerInfo info, ByteBuffer staging, int quadCount, RenderCompat.PipelineHandle pipeline) {
			this.info = info;
			this.staging = staging;
			this.quadCount = quadCount;
			this.pipeline = pipeline;
		}
	}

	/** Lets a caller drop whole layers at build time, before anything is uploaded. */
	@FunctionalInterface
	public interface LayerFilter {
		boolean keep(RenderLayerInfo info);
	}

	/** Why the last {@link #from} returned an unsupported mesh; read straight after, render thread only. */
	public static String failure = "";

	public static DisplayMesh from(CapturedBlockModel captured, LayerFilter filter, boolean faded) {
		List<Layer> layers = new ArrayList<>(captured.layerCount());
		java.util.Set<TextureAtlasSprite> sprites = new java.util.LinkedHashSet<>(0);
		boolean supported = captured.layerCount() > 0;
		boolean anySorted = false;
		boolean anyGlintPass = false;
		//? if >=1.21.9 {
		if (!supported) failure = "captured nothing (" + kite.ultimateentityrenderer.client.cache.CapturingSubmitNodeCollector.trace() + ")";
		//?} else {
		/*if (!supported) failure = "captured nothing";
		*///?}

		for (int index = 0; index < captured.layerCount(); index++) {
			int vertexCount = captured.vertexCount(index);

			// Quads only. Anything else cannot be fed by the shared index buffer.
			if (vertexCount < 4 || (vertexCount & 3) != 0) {
				failure = "not quads (" + vertexCount + " vertices)";
				supported = false;
				break;
			}

			Optional<RenderLayerInfo> info = RenderLayerInfo.resolve(captured.layer(index), captured.isBackground(index));
			if (info.isEmpty()) {
				failure = "layer not describable: " + captured.layer(index);
				supported = false;
				break;
			}

			if (filter != null && !filter.keep(info.get())) {
				continue;
			}

			// Compiled now, at build time, so a pipeline that does not compile makes this mesh
			// unsupported - the display then stays on the vanilla path - instead of vanishing at draw time.
			RenderCompat.PipelineHandle compiled = DisplayPipelines.INSTANCE.get(info.get());
			if (compiled == null) {
				failure = "pipeline did not compile: " + captured.layer(index);
				supported = false;
				break;
			}

			// Half-transparent pixels need vanilla's sorting. So does depth-tested text, in a list of its own (it keeps its
			// depth write): unsorted, two overlapping panels swapped places whenever one of them was redone and the
			// other replayed, which blinked.
			// Before 26.3 a glint is a pass of its own, which only lands where its depth matches.
			boolean glintPass = info.get().separateGlint();
			boolean translucent = info.get().blends() && info.get().hasTexture() && !info.get().isTextLayer()
					&& !DroConfig.get().instancing.translucentTextures
					&& !glintPass
					// The energy swirl (the emissive scrolling layer) adds its colour without writing depth: order does not
					// matter, and the Improved Transparency pipelines cannot add.
					&& !(info.get().scroll() && info.get().emissive())
					// A scrolling layer samples elsewhere than its captured UVs, so the breeze wind always goes sorted.
					&& (faded || info.get().scroll() || AnimatedSpriteScan.translucent(info.get(), captured.floatData(index), vertexCount));
			translucent |= info.get().blends() && info.get().isTextLayer() && info.get().depthTest();
			// See-through text too, where vanilla draws it display by display (background, then glyphs); 1.21.9 to
			// 1.21.11 draw every background after every glyph, which the unsorted batches already do.
			//? if <1.21.9 || >=26.1 {
			translucent |= info.get().seeThrough();
			//?}
			anySorted |= translucent;
			RenderLayerInfo original = info.get();
			boolean keepsDepth = original.isTextLayer() && original.depthTest();
			//? if >=26.2 && <26.3 {
			/*// Improved Transparency on 26.2 composites its targets by depth: a layer without it sinks behind text.
			keepsDepth |= net.minecraft.client.Minecraft.getInstance().options.improvedTransparency().get();
			*///?}
			if (translucent && !keepsDepth) {
				info = Optional.of(original.withoutDepthWrite());
				if (info.get() != original) {
					compiled = DisplayPipelines.INSTANCE.get(info.get());
					if (compiled == null) {
						failure = "pipeline did not compile: " + captured.layer(index);
						supported = false;
						break;
					}
				}
			}
			anyGlintPass |= glintPass;
			// A sorted layer is drawn after the glint, which would then find no depth to match.
			if (anySorted && anyGlintPass) {
				failure = "glint over a half-transparent layer";
				supported = false;
				break;
			}
			// An animated sprite keeps a fixed place in the atlas - the animation swaps the pixels
			// there - so the baked UVs stay right and only the sprite's own ticking has to be kept
			// alive. Collect them and instance the mesh anyway.
			TextureAtlasSprite[] found = AnimatedSpriteScan.collect(
					info.get(), captured.floatData(index), vertexCount);

			if (found == AnimatedSpriteScan.UNKNOWN
					|| (found.length > 0 && !canAnimate())) {
				failure = found == AnimatedSpriteScan.UNKNOWN ? "atlas unreadable" : "animated sprite, cannot keep it ticking";
				supported = false;
				break;
			}
			for (TextureAtlasSprite sprite : found) sprites.add(sprite);

			RenderCompat.PipelineHandle[] oit = null;
			//? if >=26.3 {
			// See-through text has a pass of its own after the Improved Transparency ones.
			if (translucent && !original.seeThrough()) {
				oit = DisplayPipelines.INSTANCE.oit(original);
				if (oit == null) {
					failure = "pipeline did not compile: " + captured.layer(index);
					supported = false;
					break;
				}
			}
			//?}

			Layer layer = new Layer(
					info.get(),
					interleave(captured.floatData(index), captured.intData(index), vertexCount),
					vertexCount >> 2,
					compiled);
			layer.sorted = translucent;
			// Vanilla's see-through text shader reads no lightmap; ours does, so these vertices are lit fully.
			if (original.seeThrough()) {
				for (int at = 24; at < (vertexCount >> 2) * 4 * DisplayVertexFormat.VERTEX_STRIDE; at += DisplayVertexFormat.VERTEX_STRIDE) {
					layer.staging.putInt(at, 0x00F000F0);
				}
			}
			if (translucent && !info.get().isTextLayer()) innerFirst(layer.staging, vertexCount >> 2);
			layer.oit = oit;
			layers.add(layer);
		}

		if (!supported) {
			for (Layer layer : layers) {
				MemoryUtil.memFree(layer.staging);
			}
			return unsupported();
		}

		// A glint pass lands only on depth its base has written, and the immediate-mode renderers ask for it first.
		if (anyGlintPass) layers.sort(java.util.Comparator.comparing(layer -> layer.info.separateGlint()));

		return new DisplayMesh(layers, true, sprites.toArray(NO_SPRITES));
	}

	/**
	 * Whether an animated mesh can be kept alive on this setup.
	 *
	 * <p>Signalling needs Sodium's sprite API. Without Sodium vanilla advances everything anyway;
	 * with Sodium but no usable API there is no way to keep it moving, so such displays stay on the
	 * CPU path, which already handles them.
	 */
	private static boolean canAnimate() {
		DroConfig.AnimatedTexturePolicy policy = DroConfig.get().animatedTextures;
		if (policy == DroConfig.AnimatedTexturePolicy.BYPASS) return false;
		if (policy == DroConfig.AnimatedTexturePolicy.CACHE) return true;
		return !kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat.needsFallback();
	}

	/** Packs the captured arrays into the interleaved layout the vertex shader expects. */
	private static ByteBuffer interleave(float[] floats, int[] ints, int vertexCount) {
		ByteBuffer buffer = MemoryUtil.memAlloc(vertexCount * DisplayVertexFormat.VERTEX_STRIDE)
				.order(ByteOrder.nativeOrder());

		int fo = 0;
		int io = 0;
		for (int vertex = 0; vertex < vertexCount;
			 vertex++, fo += CapturingVertexConsumer.FLOATS, io += CapturingVertexConsumer.INTS) {

			buffer.putFloat(floats[fo]);
			buffer.putFloat(floats[fo + 1]);
			buffer.putFloat(floats[fo + 2]);

			// Captured as ARGB; the attribute is read as RGBA.
			int argb = ints[io];
			buffer.put((byte) (argb >> 16));
			buffer.put((byte) (argb >> 8));
			buffer.put((byte) argb);
			buffer.put((byte) (argb >>> 24));

			buffer.putFloat(floats[fo + 3]);
			buffer.putFloat(floats[fo + 4]);

			// Captured light is packed as u | v << 16 and stays that way; the shader treats a zero
			// here as "take the instance light" so emissive materials survive.
			int light = ints[io + 2];
			buffer.putShort((short) light);
			buffer.putShort((short) (light >>> 16));

			buffer.put(toSignedByte(floats[fo + 5]));
			buffer.put(toSignedByte(floats[fo + 6]));
			buffer.put(toSignedByte(floats[fo + 7]));
			buffer.put((byte) 0); // pad to a 32 byte stride

		}

		return buffer.flip();
	}

	/**
	 * Puts the quads nearest the middle of the mesh first. Vanilla sorts a translucent block's quads back to front for
	 * every frame; one fixed order cannot do that, but it can keep a shell around a core (honey, slime) from hiding
	 * it: the shell, drawn first, wrote depth, and the core behind it was then rejected. Quads that are equally far
	 * (the faces of a plain cube) keep their order.
	 */
	private static void innerFirst(ByteBuffer vertices, int quadCount) {
		int stride = DisplayVertexFormat.VERTEX_STRIDE;
		float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
		float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
		for (int v = 0; v < quadCount * 4; v++) {
			float x = vertices.getFloat(v * stride), y = vertices.getFloat(v * stride + 4), z = vertices.getFloat(v * stride + 8);
			minX = Math.min(minX, x); maxX = Math.max(maxX, x);
			minY = Math.min(minY, y); maxY = Math.max(maxY, y);
			minZ = Math.min(minZ, z); maxZ = Math.max(maxZ, z);
		}
		float cx = (minX + maxX) * 0.5F, cy = (minY + maxY) * 0.5F, cz = (minZ + maxZ) * 0.5F;
		long[] keys = new long[quadCount];
		for (int q = 0; q < quadCount; q++) {
			float x = 0.0F, y = 0.0F, z = 0.0F;
			for (int v = 0; v < 4; v++) {
				int at = (q * 4 + v) * stride;
				x += vertices.getFloat(at); y += vertices.getFloat(at + 4); z += vertices.getFloat(at + 8);
			}
			float dx = x * 0.25F - cx, dy = y * 0.25F - cy, dz = z * 0.25F - cz;
			// Millimetres squared: ties between equally distant faces must stay ties.
			keys[q] = ((long) Math.round((dx * dx + dy * dy + dz * dz) * 1.0E6F) << 24) | q;
		}
		java.util.Arrays.sort(keys);
		byte[] original = new byte[quadCount * 4 * stride];
		vertices.get(0, original);
		for (int q = 0; q < quadCount; q++) {
			vertices.put(q * 4 * stride, original, (int) (keys[q] & 0xFFFFFF) * 4 * stride, 4 * stride);
		}
	}

	private static byte toSignedByte(float normal) {
		float clamped = Math.max(-1.0F, Math.min(1.0F, normal));
		return (byte) Math.round(clamped * 127.0F);
	}

	public boolean isSupported() {
		return supported && !closed;
	}

	boolean allDepthTested() {
		for (Layer layer : layers) if (!layer.info.depthTest()) return false;
		return true;
	}

	public int layerCount() {
		return layers.size();
	}

	public RenderLayerInfo layerInfo(int index) {
		return layers.get(index).info;
	}

	public boolean layerSorted(int index) {
		return layers.get(index).sorted;
	}

	public RenderCompat.PipelineHandle[] layerOitPipelines(int index) {
		return layers.get(index).oit;
	}

	public RenderCompat.PipelineHandle layerPipeline(int index) {
		return layers.get(index).pipeline;
	}

	/**
	 * False while a layer still points at a default player skin.
	 *
	 * <p>Skins arrive asynchronously. A head captured before its skin resolves bakes in a layer
	 * that references Steve or Alex, and since the texture is looked up from that identifier every
	 * frame, it would stay wrong forever. Real skins are registered under {@code minecraft:skins/…}
	 * while the fallbacks live under {@code textures/entity/player/…}, so the identifier alone says
	 * whether the capture is worth keeping.
	 */
	public boolean isStable() {
		for (Layer layer : layers) {
			if (!layer.info.hasTexture()) continue;

			if (layer.info.textureId().getPath().startsWith("textures/entity/player/")) {
				return false;
			}
		}
		return true;
	}

	/**
	 * True when a layer draws glyphs from a font page other than the default one.
	 *
	 * <p>Unifont text comes out smeared through the instanced path and the cause is not in the
	 * layer: logging every property of both font layers shows {@code default/0} and
	 * {@code uniform/0} agreeing on shader, cutout, filter, blend, depth and bias. Whatever differs
	 * lives in the texture object or in how those glyphs are emitted. Until that is pinned down,
	 * such text is left to the vanilla renderer.
	 */
	public boolean usesNonDefaultFont() {
		for (Layer layer : layers) {
			if (!layer.info.hasTexture()) continue;

			// Font pages are registered as "<font>/<page>" - default/0, uniform/0 and so on.
			String path = layer.info.textureId().getPath();
			if (FONT_PAGE.matcher(path).matches() && !path.startsWith("default/")) {
				return true;
			}
		}
		return false;
	}

	private static final java.util.regex.Pattern FONT_PAGE =
			java.util.regex.Pattern.compile("[a-z0-9_]+/\\d+");


	/** Uploads on first use; safe to call every frame. */
	public void upload(InstancedMeshPool pool) {
		if (uploaded || closed || !supported) return;
		uploaded = true;

		float[] anchor = textAnchor();
		for (Layer layer : layers) {
			// A sorted layer keeps a pool slot of its own: its records go down a different draw.
			layer.mesh = pool.get(layer.staging, layer.quadCount, layer.info.poolStateKey() * 31 + (layer.sorted ? 1 : 0));

			if (anchor != null && layer.info.isTextLayer()) {
				layer.mesh.centreX = anchor[0];
				layer.mesh.centreY = anchor[1];
				layer.mesh.centreZ = anchor[2];
			}

			MemoryUtil.memFree(layer.staging);
			layer.staging = null;
		}
	}

	/**
	 * The point a text is sorted by, the same for its background and glyphs so that neither is pulled from the other.
	 * See-through text: where vanilla measures from, the origin of the text's pixel space, one pixel inside the
	 * background quad's top left (a pixel is 0.025). Depth-tested text: the middle of the background, as vanilla's
	 * sort of the background quad does.
	 */
	private float[] textAnchor() {
		for (Layer layer : layers) {
			if (!layer.info.background()) continue;
			float minX = Float.POSITIVE_INFINITY;
			float maxY = Float.NEGATIVE_INFINITY;
			for (int at = 0; at < layer.quadCount * 4 * DisplayVertexFormat.VERTEX_STRIDE; at += DisplayVertexFormat.VERTEX_STRIDE) {
				minX = Math.min(minX, layer.staging.getFloat(at));
				maxY = Math.max(maxY, layer.staging.getFloat(at + 4));
			}
			if (layer.info.seeThrough()) return new float[] {minX + 0.025F, maxY - 0.025F, layer.staging.getFloat(8)};
			float x = 0.0F;
			float y = 0.0F;
			for (int at = 0; at < layer.quadCount * 4 * DisplayVertexFormat.VERTEX_STRIDE; at += DisplayVertexFormat.VERTEX_STRIDE) {
				x += layer.staging.getFloat(at);
				y += layer.staging.getFloat(at + 4);
			}
			return new float[] {x / (layer.quadCount * 4), y / (layer.quadCount * 4), layer.staging.getFloat(8)};
		}
		return null;
	}

	/**
	 * Only clears this display's own per-frame flag.
	 *
	 * <p>The instance counts live on the pooled meshes now, and those are reset from the manager's
	 * draw list - resetting them from here would zero a shared mesh partway through a frame, after
	 * some displays had already written into it.
	 */

	public void beginFrame() {
		active = false;
	}

	/** @return true the first time this frame, so the caller can record it as active exactly once. */
	public boolean markActive() {
		if (active) return false;
		active = true;
		return true;
	}

	/** @return the address of one instance slot on the given layer. */
	/** @return the pooled mesh backing this layer, shared with any display of the same geometry. */
	public InstancedMesh instancedMesh(int layerIndex) {
		return layers.get(layerIndex).mesh;
	}

	public int instanceCount(int layerIndex) {
		InstancedMesh mesh = layers.get(layerIndex).mesh;
		return mesh == null ? 0 : mesh.instanceCount();
	}




	public void close() {
		if (closed) return;
		closed = true;
		// Cleared so a mesh closed while it was still in the manager's active list cannot come back
		// with the flag stuck on: markActive would then refuse to re-add it, and the display would be
		// claimed by the instanced path but never actually drawn.
		active = false;

		for (Layer layer : layers) {
			// The mesh belongs to the pool, not to us: other displays may be drawing from the same
			// one. Only the staging buffer, which never leaves this object, is ours to free.
			if (layer.staging != null) MemoryUtil.memFree(layer.staging);
		}
		layers.clear();
	}
}
//?}
