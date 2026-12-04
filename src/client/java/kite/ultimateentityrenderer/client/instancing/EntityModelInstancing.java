package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.9 {

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.mixin.ModelPartAccessor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderTypes;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Instancing for entity models, one part at a time.
 *
 * <p>A model is a tree of {@link ModelPart}s, and a part is a fixed set of cuboids; animation only moves
 * the parts around. So a part is captured once - per render type, which is what carries the texture - and
 * every entity that shows it contributes only that part's matrix, exactly as a display contributes
 * its transformation. The hook sits where the model is submitted: it animates the model, walks the
 * tree the way {@code ModelPart#render} does, and records an instance per drawn part instead of
 * letting the feature renderer write the vertices later.
 *
 * <p>Everything it cannot reproduce is handed back to vanilla untouched: layers that blend, glow, scroll
 * a texture, skip the lightmap or remap UVs, and any model one of whose parts will not capture. A model is
 * instanced all-or-nothing, so an entity is never half drawn.
 */
public final class EntityModelInstancing {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/entities");

	/** One model drawn with one render type and UV mapping: its part tree, each part holding its mesh. */
	private record Plan(ModelTree.Node root, boolean sorted) {
	}

	/** Remembered "do not instance this", for a model whose layers the shader cannot describe. */
	private static final Plan REFUSED = new Plan(null, false);

	/**
	 * Model, then render type, then UV mapping, each by identity - nested maps rather than one keyed on a
	 * triple, so a lookup allocates nothing. {@link #NO_MAPPING} stands in for "no UV mapping".
	 */
	private static final Map<Model<?>, Map<RenderType, Map<Object, Plan>>> PLANS = new IdentityHashMap<>();
	private static final Map<Model<?>, Map<RenderType, Map<Object, Plan>>> FADED_PLANS = new IdentityHashMap<>();
	private static final Object NO_MAPPING = new Object();

	/** A scrolling layer is a new render type at every submit; its meshes are keyed on the first one seen. */
	private static final Map<ScrollingLayer, RenderType> SCROLLING = new HashMap<>();

	private record ScrollingLayer(Object pipeline, Object texture) {
	}

	/** Records an instance for each part the walk draws. One reused object, so a model costs no allocation. */
	private static final class InstanceSink implements ModelTree.Sink {
		DisplayInstanceManager manager;
		int light;
		int overlay;
		int tint;

		@Override
		public void accept(Object payload, PoseStack.Pose pose) {
			manager.submitMesh((DisplayMesh) payload, pose, light, overlay, tint);
		}
	}

	private static final InstanceSink SINK = new InstanceSink();
	private static final PoseStack SCRATCH = new PoseStack();

	/** True while an entity renderer is submitting; models submitted anywhere else (hands, GUI) are left alone. */
	private static boolean inEntity;
	private static boolean failed;

	private EntityModelInstancing() {
	}

	public static void enterEntity() {
		inEntity = true;
	}

	public static void exitEntity() {
		inEntity = false;
	}

	/** Reset at the start of a frame, in case an exception left the flag set. */
	public static void beginFrame() {
		inEntity = false;
	}

	/**
	 * Set while armour is submitted whose glint is a second submit: that pass draws only where its depth equals
	 * what is already there, which holds for vanilla's own vertices and not for ours.
	 */
	public static boolean glintPassFollows;

	/** Set while armour is submitted whose first layer is followed by a glint pass: both are instanced, or neither. */
	public static boolean armorGlint;
	private static boolean glintBaseInstanced;

	public static void endArmor() {
		glintPassFollows = false;
		armorGlint = false;
		glintBaseInstanced = false;
	}

	/** Called when the meshes the plans point at are closed. */
	public static void clear() {
		PLANS.clear();
		FADED_PLANS.clear();
		SCROLLING.clear();
	}

	/**
	 * @return true when the model was recorded as instances and the vanilla submit must be cancelled
	 */
	@SuppressWarnings("unchecked")
	public static boolean tryInstance(
			Model<?> model,
			Object state,
			PoseStack poseStack,
			RenderType renderType,
			int lightCoords,
			int overlayCoords,
			int tintedColor,
			Object uvMapping,
			int outlineColor,
			int order) {
		if (!inEntity || failed) return false;

		DisplayInstanceManager manager = DisplayInstancing.manager();
		if (!DisplayInstancing.isActive() || !DroConfig.get().instancing.entityModels || !manager.isCollecting()) {
			return false;
		}
		// A boat's water mask hides the water inside it: a depth-only submit of its own that vanilla orders
		// ahead of the water phase. It is not something to instance and not worth a log line or a build.
		//? if >=1.21.11 {
		if (renderType == RenderTypes.waterMask()) return false;
		//?} else {
		/*if (renderType == RenderType.waterMask()) return false;
		*///?}
		// The outline-only submit a glowing model is sent back as, below: vanilla's to draw.
		if (outlineColor != 0 && renderType.isOutline()) return false;
		DroStats.entityModelRendered();

		DisplayMeshCache cache = manager.cache();
		//? if <26.2 {
		/*if (outlineColor != 0) {
			cache.countSkip("model: glowing");
			return false;
		}
		*///?}
		// Blended layers are allowed when they are the plain entity shader (checked per part below), but
		// drawn at the end of the solid pass rather than ordered by vanilla's translucency pass.
		if (renderType.isOutline()) {
			cache.countSkip("model: outline layer");
			return false;
		}
		if (glintPassFollows) {
			cache.countSkip("model: glint pass follows");
			return false;
		}
		// The glint lands only on depth our own base wrote.
		boolean glint = renderType == RenderCompat.armorGlintPass();
		if (glint && !glintBaseInstanced) {
			cache.countSkip("model: glint over a vanilla model");
			return false;
		}
		try {
			if (RenderLayerInfo.scrolls(renderType)) {
				org.joml.Matrix4f scroll = RenderCompat.textureMatrix(renderType);
				// Only a shift can be carried per instance.
				if (scroll.m00() != 1.0F || scroll.m11() != 1.0F || scroll.m01() != 0.0F || scroll.m10() != 0.0F) return false;
				overlayCoords = packOffset(scroll.m30()) | packOffset(scroll.m31()) << 16;
				RenderType seen = renderType;
				renderType = SCROLLING.computeIfAbsent(
						new ScrollingLayer(RenderLayerInfo.pipelineOf(seen), RenderLayerInfo.textureOf(seen)), k -> seen);
			}
			// A model faded by its tint (a see-through teammate, a ghost) is drawn sorted.
			Plan plan = plan(model, renderType, uvMapping, manager, (tintedColor >>> 24) != 0xFF);
			if (plan == null || plan == REFUSED) return false;
			if (armorGlint && !glint) {
				// Not until the glint can follow, and never under a base that is sorted after it.
				Plan over = plan(model, RenderCompat.armorGlintPass(), null, manager, false);
				if (over == null || over == REFUSED || plan.sorted()) {
					cache.countSkip("model: glint cannot follow");
					return false;
				}
			}

			((Model<Object>) model).setupAnim(state);

			SCRATCH.last().set(poseStack.last());
			SINK.manager = manager;
			SINK.light = lightCoords;
			SINK.overlay = overlayCoords;
			SINK.tint = tintedColor;
			manager.layerOrder = order;
			ModelTree.walk(plan.root(), SCRATCH, SINK);
		} catch (RuntimeException e) {
			// Better to stop instancing models than to take the frame down with it.
			failed = true;
			LOGGER.error("Entity model instancing failed and has been switched off for this session", e);
			return false;
		} finally {
			manager.layerOrder = 0;
		}

		if (armorGlint && !glint) glintBaseInstanced = true;
		DroStats.entityModelInstanced();
		return true;
	}

	/** A texture offset's fraction in sixteen bits, as {@code display_instanced.vsh} reads it back under SCROLL. */
	private static int packOffset(float offset) {
		return (int) ((offset - (float) Math.floor(offset)) * 65536.0F) & 0xFFFF;
	}

	/**
	 * @return the plan, or null while some part has no mesh yet (a skin still arriving) or never will;
	 * {@link #REFUSED} when the layers cannot be reproduced at all.
	 */
	private static Plan plan(Model<?> model, RenderType renderType, Object uvMapping, DisplayInstanceManager manager, boolean faded) {
		Map<Object, Plan> byMapping = (faded ? FADED_PLANS : PLANS)
				.computeIfAbsent(model, m -> new IdentityHashMap<>())
				.computeIfAbsent(renderType, t -> new IdentityHashMap<>());
		Object planKey = uvMapping == null ? NO_MAPPING : uvMapping;
		Plan known = byMapping.get(planKey);
		if (known != null) return known;

		DisplayMeshCache cache = manager.cache();
		Map<ModelPart, DisplayMesh> meshes = new IdentityHashMap<>();
		boolean sorted = false;

		for (ModelPart part : model.allParts()) {
			if (part.isEmpty()) continue;

			DisplayMeshKey key = new DisplayMeshKey.ModelPart(part, renderType, uvMapping, faded);
			DisplayMesh mesh = cache.get(key, (stack, buffers) -> {
				// A UV mapping rewrites the part's 0..1 UVs into a sprite's region; it is static, so it is
				// applied here and baked in.
				VertexConsumer buffer = buffers.getBuffer(renderType);
				buffer = RenderCompat.wrapUv(buffer, uvMapping);
				((ModelPartAccessor) (Object) part).dro$compile(
						stack.last(), buffer,
						CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY, -1);
				return true;
			});
			if (mesh == null) {
				cache.countFallback(key);
				return null;
			}

			for (int layer = 0; layer < mesh.layerCount(); layer++) {
				sorted |= mesh.layerSorted(layer);
				if (!mesh.layerInfo(layer).separateGlint() && !mesh.layerInfo(layer).isPlainEntityLayer()) {
					cache.countSkip(
							"model: layer needs more than the plain entity shader", mesh.layerInfo(layer).describePipeline());
					byMapping.put(planKey, REFUSED);
					return REFUSED;
				}
			}
			meshes.put(part, mesh);
		}

		Plan plan = new Plan(ModelTree.build(
				model.root(),
				part -> ((ModelPartAccessor) (Object) part).dro$children().values(),
				meshes::get), sorted);
		byMapping.put(planKey, plan);
		return plan;
	}
}
//?}
