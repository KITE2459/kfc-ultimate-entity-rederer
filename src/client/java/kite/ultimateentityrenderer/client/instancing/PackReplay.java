package kite.ultimateentityrenderer.client.instancing;

//? if >=26.3 {

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=26.4 {
/*import com.mojang.blaze3d.vertex.VertexFormat;
*///?} else {
import com.mojang.renderpearl.api.vertex.VertexFormat;
//?}
//? if >=26.4 {
/*import com.mojang.blaze3d.vertex.VertexFormatElement;
*///?} else {
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
//?}
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumer;
import kite.ultimateentityrenderer.client.cache.CapturingVertexConsumerProvider;
import kite.ultimateentityrenderer.client.cache.LayerBuffers;
import kite.ultimateentityrenderer.client.compat.SodiumSpriteCompat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.CustomFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;

/**
 * The shader-pack path for block and item displays. A pack cannot see our instanced draw, so the geometry
 * still has to go through the game's own buffers; this keeps each display's vertices ready in the buffer's
 * own (Iris extended) format, moves them to the display's place and copies them in one go through Sodium's
 * {@code VertexBufferWriter}, which Iris leaves alone. The pack's own programs draw them, shadows included.
 *
 * <p>Needs Sodium and Iris (Iris requires Sodium). Anything that goes wrong switches the path off for the
 * rest of the session and the displays are drawn by the vanilla renderer.
 *
 * <p>ponytail: 26.3 only, block and item displays only. Text, entities and older versions stay vanilla under
 * a pack; each needs its own check against the pack's picture.
 */
public final class PackReplay {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/replay");
	/** A player head still on a placeholder skin is looked at again this many ticks later. */
	private static final int SKIN_RETRY_TICKS = 20;

	private static final Class<?> WRITER;
	private static final MethodHandle PUSH;
	private static final MethodHandle[] IRIS_IDS;
	/** Setters for block entity and item id, in that order, and the pack's item id map. */
	private static final MethodHandle[] IRIS_SET;
	private static final MethodHandle ITEM_ID_MAP;

	static {
		Class<?> writer = null;
		MethodHandle push = null;
		MethodHandle[] ids = null;
		MethodHandle[] set = null;
		MethodHandle itemIds = null;
		if (FabricLoader.getInstance().isModLoaded("sodium") && FabricLoader.getInstance().isModLoaded("iris")) {
			try {
				writer = Class.forName("net.caffeinemc.mods.sodium.api.vertex.buffer.VertexBufferWriter");
				push = MethodHandles.publicLookup()
						.findVirtual(writer, "push", MethodType.methodType(
								void.class, MemoryStack.class, long.class, int.class, VertexFormat.class))
						.asType(MethodType.methodType(
								void.class, Object.class, MemoryStack.class, long.class, int.class, VertexFormat.class));

				Class<?> state = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
				Object instance = state.getField("INSTANCE").get(null);
				String[] getters = {"getCurrentRenderedEntity", "getCurrentRenderedBlockEntity", "getCurrentRenderedItem"};
				ids = new MethodHandle[getters.length];
				for (int i = 0; i < getters.length; i++) {
					ids[i] = MethodHandles.publicLookup()
							.findVirtual(state, getters[i], MethodType.methodType(int.class))
							.bindTo(instance);
				}
				String[] setters = {"setCurrentBlockEntity", "setCurrentRenderedItem"};
				set = new MethodHandle[setters.length];
				for (int i = 0; i < setters.length; i++) {
					set[i] = MethodHandles.publicLookup()
							.findVirtual(state, setters[i], MethodType.methodType(void.class, int.class))
							.bindTo(instance);
				}
				Class<?> settings = Class.forName("net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings");
				Class<?> map = Class.forName("it.unimi.dsi.fastutil.objects.Object2IntFunction");
				itemIds = MethodHandles.publicLookup()
						.findVirtual(settings, "getItemIds", MethodType.methodType(map))
						.bindTo(settings.getField("INSTANCE").get(null))
						.asType(MethodType.methodType(Object.class));
			} catch (Throwable e) {
				LOGGER.warn("shader-pack replay unavailable", e);
				push = null;
			}
		}
		WRITER = writer;
		PUSH = push;
		IRIS_IDS = ids;
		IRIS_SET = set;
		ITEM_ID_MAP = itemIds;
	}

	/** One layer: the captured vertices, and their bytes in the buffer format once a frame has built them. */
	private static final class Layer {
		final CapturedBlockModel model;
		final int index;
		/** Sodium only advances the sprites marked as in use, and nothing here reads a quad that would mark them. */
		final TextureAtlasSprite[] animated;
		VertexFormat format;
		ByteBuffer template;
		ByteBuffer scratch;
		int position, light, normal, tangent, entity;

		Layer(CapturedBlockModel model, int index, TextureAtlasSprite[] animated) {
			this.model = model;
			this.index = index;
			this.animated = animated;
		}
	}

	/** A display's layers and the ids Iris had set while the game drew it. */
	private static final class Model {
		final Layer[] layers;
		final int blockEntity;
		final int item;
		long markedTick = Long.MIN_VALUE;

		Model(Layer[] layers, int blockEntity, int item) {
			this.layers = layers;
			this.blockEntity = blockEntity;
			this.item = item;
		}
	}

	private static final Model UNSUPPORTED = new Model(new Layer[0], 0, 0);
	private static final Map<DisplayMeshKey, Model> CACHE = new HashMap<>();
	/** The ids belong to the pack that was loaded when they were recorded. */
	private static Object cachedFor;
	/** Keys waiting for a player skin, with the tick to try them again. */
	private static final Map<DisplayMeshKey, Long> SKIN_PENDING = new HashMap<>();
	private static boolean broken;
	private static final Vector3f SCRATCH = new Vector3f();

	private PackReplay() {
	}

	public static boolean active() {
		return PUSH != null && !broken && DisplayInstancing.shaderPackActive()
				&& DroConfig.get().instancingActive() && DroConfig.get().instancing.shaderPacks;
	}

	public static int size() {
		return CACHE.size();
	}

	private static void fail(Throwable e) {
		broken = true;
		LOGGER.error("shader-pack replay failed; displays are left to the vanilla renderer", e);
	}

	/** Eviction happens between frames only: submit nodes of this frame point into the cached layers. */
	static void beginFrame() {
		if (PUSH == null || broken) return;
		try {
			Object ids = (Object) ITEM_ID_MAP.invokeExact();
			if (ids != cachedFor || CACHE.size() > DroConfig.get().instancing.maxMeshes) {
				clear();
				cachedFor = ids;
			}
		} catch (Throwable e) {
			fail(e);
		}
	}

	public static void clear() {
		for (Model model : CACHE.values()) {
			for (Layer layer : model.layers) free(layer);
		}
		CACHE.clear();
		SKIN_PENDING.clear();
	}

	private static void free(Layer layer) {
		if (layer.template != null) {
			MemoryUtil.memFree(layer.template);
			MemoryUtil.memFree(layer.scratch);
			layer.template = null;
		}
	}

	/** @return false when this display is left to the vanilla renderer. */
	public static boolean submit(DisplayMeshKey key, DisplayMeshCache.Capture capture,
			SubmitNodeCollector collector, PoseStack poseStack, int light) {
		try {
			Model display = CACHE.get(key);
			if (display == null) {
				Long retryAt = SKIN_PENDING.get(key);
				if (retryAt != null && DroStats.tick() < retryAt) return false;
				display = build(capture);
				if (display == null) {
					SKIN_PENDING.put(key, DroStats.tick() + SKIN_RETRY_TICKS);
					return false;
				}
				CACHE.put(key, display);
			}
			if (display == UNSUPPORTED) return false;

			if (display.markedTick != DroStats.tick()) {
				display.markedTick = DroStats.tick();
				for (Layer layer : display.layers) {
					for (TextureAtlasSprite sprite : layer.animated) SodiumSpriteCompat.markActive(sprite);
				}
			}

			// Banner patterns blend but are drawn with the solid geometry (submitModel honours the flag, custom
			// geometry does not); drawn after it, a deferred pack lights them differently. They have a later order.
			SubmitNodeCollection later = null;
			for (Layer layer : display.layers) {
				RenderType type = layer.model.layer(layer.index);
				if (type.hasBlending() && type.forceSolidModelPhase()) {
					if (!(collector.order(1) instanceof SubmitNodeCollection collection)) return false;
					later = collection;
				}
			}

			// A submit node keeps the ids that are current when it is made, and the game sets these two around the
			// item's own submit, which we skip.
			int blockEntity = (int) IRIS_IDS[1].invokeExact();
			int item = (int) IRIS_IDS[2].invokeExact();
			// Not for block displays: with Sodium their quads are written by a renderer Iris does not give the
			// block's id to, so the vanilla picture has none and ours must not either.
			boolean isItem = key instanceof DisplayMeshKey.Item;
			IRIS_SET[0].invokeExact(isItem ? display.blockEntity : 0);
			IRIS_SET[1].invokeExact(isItem ? display.item : 0);
			for (Layer layer : display.layers) {
				RenderType type = layer.model.layer(layer.index);
				SubmitNodeCollector.CustomGeometryRenderer renderer = (pose, consumer) -> write(layer, pose, consumer, light);
				if (type.hasBlending() && type.forceSolidModelPhase()) {
					later.solid.submit(new CustomFeatureRenderer.Submit(poseStack.last().copy(), type, renderer));
				} else {
					collector.submitCustomGeometry(poseStack, type, renderer);
				}
			}
			IRIS_SET[0].invokeExact(blockEntity);
			IRIS_SET[1].invokeExact(item);
			return true;
		} catch (Throwable e) {
			fail(e);
			return false;
		}
	}

	/** @return null while a player skin has not arrived, {@link #UNSUPPORTED} for what only vanilla can draw. */
	private static Model build(DisplayMeshCache.Capture capture) {
		CapturingVertexConsumerProvider provider =
				new CapturingVertexConsumerProvider(DroConfig.get().instancing.maxVerticesPerMesh);
		int[] ids = new int[2];
		// The ids are current exactly while the game is writing the geometry they belong to.
		LayerBuffers noting = new LayerBuffers() {
			@Override
			public VertexConsumer getBuffer(RenderType layer) {
				note();
				return provider.getBuffer(layer);
			}

			@Override
			public VertexConsumer getBackgroundBuffer(RenderType layer) {
				note();
				return provider.getBackgroundBuffer(layer);
			}

			private void note() {
				try {
					ids[0] = (int) IRIS_IDS[1].invokeExact();
					ids[1] = (int) IRIS_IDS[2].invokeExact();
				} catch (Throwable e) {
					fail(e);
				}
			}
		};
		if (!capture.draw(new PoseStack(), noting)) return UNSUPPORTED;
		CapturedBlockModel model = provider.build();
		if (model == null || model.layerCount() == 0) return UNSUPPORTED;

		Layer[] layers = new Layer[model.layerCount()];
		for (int i = 0; i < layers.length; i++) {
			RenderType type = model.layer(i);
			VertexFormat format = type.format();
			// Entity-like quads only: the template is written as DefaultVertexFormat.ENTITY.
			if ((model.vertexCount(i) & 3) != 0 || type.primitiveTopology() != PrimitiveTopology.QUADS
					|| !format.contains("UV1") || !format.contains("Normal")) {
				return UNSUPPORTED;
			}
			if (RenderLayerInfo.textureOf(type).map(t -> t.getPath().startsWith("textures/entity/player/")).orElse(false)) {
				return null;
			}
			TextureAtlasSprite[] animated = AnimatedSpriteScan.collect(type, model.floatData(i), model.vertexCount(i));
			if (animated == AnimatedSpriteScan.UNKNOWN) return UNSUPPORTED;
			layers[i] = new Layer(model, i, animated);
		}
		return new Model(layers, ids[0], ids[1]);
	}

	/** Writes the layer once at the origin the ordinary way, so Iris fills in its own attributes, and keeps the bytes. */
	private static void template(Layer layer) {
		float[] f = layer.model.floatData(layer.index);
		int[] n = layer.model.intData(layer.index);
		int count = layer.model.vertexCount(layer.index);
		try (ByteBufferBuilder bytes = new ByteBufferBuilder(count * 64)) {
			BufferBuilder builder = new BufferBuilder(bytes, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
			for (int v = 0; v < count; v++) {
				int a = v * CapturingVertexConsumer.FLOATS;
				int b = v * CapturingVertexConsumer.INTS;
				builder.addVertex(f[a], f[a + 1], f[a + 2])
						.setColor(n[b])
						.setUv(f[a + 3], f[a + 4])
						.setOverlay(n[b + 1])
						.setLight(n[b + 2])
						.setNormal(f[a + 5], f[a + 6], f[a + 7]);
			}
			try (MeshData mesh = builder.buildOrThrow()) {
				ByteBuffer data = mesh.vertexBuffer();
				//? if >=26.4 {
				/*layer.format = DefaultVertexFormat.ENTITY;
				*///?} else {
				layer.format = mesh.drawState().format();
				//?}
				layer.template = MemoryUtil.memAlloc(data.remaining()).order(ByteOrder.nativeOrder());
				layer.template.put(0, data, data.position(), data.remaining());
				layer.scratch = MemoryUtil.memAlloc(data.remaining()).order(ByteOrder.nativeOrder());
			}
		}
		layer.position = offset(layer.format, "Position");
		layer.light = offset(layer.format, "UV2");
		layer.normal = offset(layer.format, "Normal");
		layer.tangent = offset(layer.format, "at_tangent");
		layer.entity = offset(layer.format, "iris_Entity");
	}

	private static int offset(VertexFormat format, String name) {
		VertexFormatElement element = format.getElement(name);
		return element == null ? -1 : element.offset();
	}

	private static void write(Layer layer, PoseStack.Pose pose, VertexConsumer consumer, int light) {
		if (!WRITER.isInstance(consumer)) {
			writeSlow(layer, pose, consumer, light);
			return;
		}
		if (layer.template == null) template(layer);

		ByteBuffer out = layer.scratch;
		out.put(0, layer.template, 0, layer.template.capacity());
		int count = layer.model.vertexCount(layer.index);
		int stride = layer.format.getVertexSize();
		int[] ints = layer.model.intData(layer.index);
		Matrix4f matrix = pose.pose();
		Matrix3f normals = pose.normal();
		try (MemoryStack stack = MemoryStack.stackPush()) {
			long ids = layer.entity < 0 ? 0 : irisIds();
			int normalIn = 0, normalOut = 0, tangentIn = 0, tangentOut = 0;
			// Under a mirroring transform Iris's face normal, taken from the moved corners, points inwards; the pack
			// lights the vanilla draw with that one, so ours is turned the same way. The tangent's handedness
			// byte then stays as it is.
			boolean mirrored = matrix.determinant3x3() < 0;
			for (int v = 0, at = 0; v < count; v++, at += stride) {
				int p = at + layer.position;
				matrix.transformPosition(out.getFloat(p), out.getFloat(p + 4), out.getFloat(p + 8), SCRATCH);
				out.putFloat(p, SCRATCH.x).putFloat(p + 4, SCRATCH.y).putFloat(p + 8, SCRATCH.z);
				out.putInt(at + layer.light, brightest(light, ints[v * CapturingVertexConsumer.INTS + 2]));
				// Faces repeat the same direction vertex after vertex, so it is turned once per run.
				int normal = out.getInt(at + layer.normal);
				if (v == 0 || normal != normalIn) {
					normalIn = normal;
					normals.transform(unpack(normal, 0), unpack(normal, 8), unpack(normal, 16), SCRATCH).normalize();
					if (mirrored) SCRATCH.negate();
					normalOut = pack(SCRATCH, normal);
				}
				out.putInt(at + layer.normal, normalOut);
				if (layer.tangent >= 0) {
					int tangent = out.getInt(at + layer.tangent);
					if (v == 0 || tangent != tangentIn) {
						tangentIn = tangent;
						matrix.transformDirection(unpack(tangent, 0), unpack(tangent, 8), unpack(tangent, 16), SCRATCH).normalize();
						tangentOut = pack(SCRATCH, tangent);
					}
					out.putInt(at + layer.tangent, tangentOut);
				}
				if (layer.entity >= 0) out.putLong(at + layer.entity, ids);
			}
			PUSH.invokeExact((Object) consumer, stack, MemoryUtil.memAddress(out), count, layer.format);
		} catch (Throwable e) {
			fail(e);
		}
	}

	/** Entity, block entity and item id as Iris lays them out: three shorts and a zero. */
	private static long irisIds() throws Throwable {
		long entity = (int) IRIS_IDS[0].invokeExact() & 0xFFFFL;
		long blockEntity = (int) IRIS_IDS[1].invokeExact() & 0xFFFFL;
		long item = (int) IRIS_IDS[2].invokeExact() & 0xFFFFL;
		return entity | blockEntity << 16 | item << 32;
	}

	private static float unpack(int packed, int shift) {
		return (byte) (packed >> shift) / 127f;
	}

	/** Packs a direction into signed bytes, keeping the fourth byte of {@code old}. */
	private static int pack(Vector3f v, int old) {
		return ((int) (v.x * 127f) & 0xFF)
				| ((int) (v.y * 127f) & 0xFF) << 8
				| ((int) (v.z * 127f) & 0xFF) << 16
				| old & 0xFF000000;
	}

	/** Per component, as the instanced shader does: a block's own light against the display's. */
	private static int brightest(int a, int b) {
		return Math.max(a & 0xFFFF, b & 0xFFFF) | Math.max(a >>> 16, b >>> 16) << 16;
	}

	/** A consumer that cannot take bytes (an outline or foil wrapper): same geometry, one vertex at a time. */
	private static void writeSlow(Layer layer, PoseStack.Pose pose, VertexConsumer consumer, int light) {
		float[] f = layer.model.floatData(layer.index);
		int[] n = layer.model.intData(layer.index);
		for (int v = 0; v < layer.model.vertexCount(layer.index); v++) {
			int a = v * CapturingVertexConsumer.FLOATS;
			int b = v * CapturingVertexConsumer.INTS;
			pose.pose().transformPosition(f[a], f[a + 1], f[a + 2], SCRATCH);
			consumer.addVertex(SCRATCH.x, SCRATCH.y, SCRATCH.z)
					.setColor(n[b])
					.setUv(f[a + 3], f[a + 4])
					.setOverlay(n[b + 1])
					.setLight(brightest(light, n[b + 2]))
					.setNormal(pose, f[a + 5], f[a + 6], f[a + 7]);
		}
	}
}
//?}
