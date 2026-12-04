package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.IdentityHashMap;
import java.util.Map;
import kite.ultimateentityrenderer.client.DroConfig;
import kite.ultimateentityrenderer.client.DroStats;
import kite.ultimateentityrenderer.client.cache.CapturedBlockModel;
import kite.ultimateentityrenderer.client.mixin.ModelPartAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Entity models before the submit pipeline (1.21 to 1.21.8), one part tree at a time.
//
// A renderer there animates its model and then calls ModelPart.render on the root with a buffer it got from
// the buffer source. The hook sits on that call: when the buffer is exactly what BufferSource.getBuffer handed
// out (which tells the render type; an outline or sprite wrapper is not recognised and is left to vanilla, and
// of the foil wrappers only armour's is: both its layers are instanced, or neither), the tree is walked the way ModelPart.render would and one instance is recorded per drawn part,
// each part's cubes having been captured once per render type. All or nothing per tree, and only inside an
// entity renderer, so block entities, hands and menus are untouched.
public final class PartModelInstancing {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/entities");

	private record Plan(ModelTree.Node root, boolean sorted) {
	}

	private static final Plan REFUSED = new Plan(null, false);

	// Root part, then render type, both by identity.
	private static final Map<ModelPart, Map<RenderType, Plan>> PLANS = new IdentityHashMap<>();
	private static final Map<ModelPart, Map<RenderType, Plan>> FADED_PLANS = new IdentityHashMap<>();

	// The buffers BufferSource.getBuffer handed out most recently, with the layer each one is for.
	private static final int RING = 16;
	private static final VertexConsumer[] RING_BUFFERS = new VertexConsumer[RING];
	private static final RenderType[] RING_TYPES = new RenderType[RING];
	private static int ringNext;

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

	// The last buffer that writes to both armour's glint and its base.
	private static VertexConsumer pairBuffer;
	private static RenderType pairBase;
	private static RenderType pairGlint;

	// Set while a trimmed armour piece is drawn that has to stay vanilla.
	private static boolean vanillaPiece;
	// Whether the base of the armour piece being drawn was instanced. 1.21 and 1.21.1 draw its glint as a tree of
	// its own afterwards, which lands only on depth our own base wrote.
	private static boolean pieceInstanced;

	private static boolean inEntity;
	// True while vanilla is drawing a tree itself, so the recursive calls on its children are not hooked.
	private static int vanillaDepth;
	private static boolean failed;

	private PartModelInstancing() {
	}

	public static void remember(VertexConsumer buffer, RenderType type) {
		RING_BUFFERS[ringNext] = buffer;
		RING_TYPES[ringNext] = type;
		ringNext = (ringNext + 1) & (RING - 1);
	}

	// Newest first: Iris hands the same buffer object out for several layers in turn, and the last one is current.
	private static RenderType typeOf(VertexConsumer buffer) {
		for (int k = 1; k <= RING; k++) {
			int i = (ringNext - k) & (RING - 1);
			if (RING_BUFFERS[i] == buffer) return RING_TYPES[i];
		}
		return null;
	}

	public static void rememberPair(VertexConsumer pair, VertexConsumer first, VertexConsumer second) {
		RenderType glint = typeOf(first);
		if (glint == null || glint != RenderCompat.armorGlintPass()) return;
		pairBuffer = pair;
		pairGlint = glint;
		pairBase = typeOf(second);
	}

	// The trim is a layer vanilla draws over the base with the same depth, before our instances are drawn: up to
	// 1.21.4 in a buffer flushed at once, so our base would cover it. And a glint covers the trim too.
	public static void armorPiece(ItemStack stack) {
		pieceInstanced = false;
		vanillaPiece = stack != null && stack.has(DataComponents.TRIM) && (RenderCompat.trimBeforeInstances() || stack.hasFoil());
	}

	public static void enterEntity() {
		inEntity = true;
	}

	public static boolean inEntity() {
		return inEntity;
	}

	public static void exitEntity() {
		inEntity = false;
	}

	public static void beginFrame() {
		inEntity = false;
		vanillaDepth = 0;
		vanillaPiece = false;
		pieceInstanced = false;
		pairBuffer = null;
	}

	public static void enterVanilla() {
		vanillaDepth++;
	}

	public static void exitVanilla() {
		if (vanillaDepth > 0) vanillaDepth--;
	}

	public static boolean nested() {
		return vanillaDepth > 0;
	}

	public static void clear() {
		PLANS.clear();
		FADED_PLANS.clear();
	}

	// @return true when the tree was recorded as instances and the vanilla render must be cancelled
	public static boolean tryInstance(ModelPart root, PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color) {
		if (!inEntity || failed || vanillaDepth > 0) return false;

		DisplayInstanceManager manager = DisplayInstancing.manager();
		if (!DisplayInstancing.isActive() || !DroConfig.get().instancing.entityModels || !manager.isCollecting()) return false;

		RenderType renderType = typeOf(buffer);
		RenderType glint = null;
		if (renderType == null && buffer == pairBuffer) {
			renderType = pairBase;
			glint = pairGlint;
		}
		if (renderType == null) return false;
		if (renderType == RenderType.waterMask()) return false;
		DroStats.entityModelRendered();

		DisplayMeshCache cache = manager.cache();
		if (vanillaPiece) {
			cache.countSkip("model: trimmed armour");
			return false;
		}
		boolean glintAlone = renderType == RenderCompat.armorGlintPass();
		if (glintAlone && !pieceInstanced) {
			cache.countSkip("model: glint over a vanilla model");
			return false;
		}
		if (renderType.isOutline()) {
			cache.countSkip("model: outline layer");
			return false;
		}
		try {
			// A model faded by its tint (a see-through teammate, a ghost) is drawn sorted.
			Plan plan = plan(root, renderType, manager, (color >>> 24) != 0xFF);
			if (plan == null || plan == REFUSED) return false;
			Plan over = null;
			if (glint != null) {
				over = plan(root, glint, manager, false);
				// a sorted base would be drawn after its glint, which would then find no depth to match
				if (over == null || over == REFUSED || plan.sorted()) {
					cache.countSkip("model: glint cannot follow");
					return false;
				}
			}

			SCRATCH.last().pose().set(poseStack.last().pose());
			SCRATCH.last().normal().set(poseStack.last().normal());
			SINK.manager = manager;
			SINK.light = light;
			SINK.overlay = overlay;
			SINK.tint = color;
			ModelTree.walk(plan.root(), SCRATCH, SINK);
			if (over != null) {
				SINK.tint = -1;
				ModelTree.walk(over.root(), SCRATCH, SINK);
			}
		} catch (RuntimeException e) {
			failed = true;
			LOGGER.error("Entity model instancing failed and has been switched off for this session", e);
			return false;
		}

		if (!glintAlone) pieceInstanced = true;
		DroStats.entityModelInstanced();
		return true;
	}

	private static Plan plan(ModelPart root, RenderType renderType, DisplayInstanceManager manager, boolean faded) {
		Map<RenderType, Plan> byType = (faded ? FADED_PLANS : PLANS).computeIfAbsent(root, p -> new IdentityHashMap<>());
		Plan known = byType.get(renderType);
		if (known != null) return known;

		DisplayMeshCache cache = manager.cache();
		Map<ModelPart, DisplayMesh> meshes = new IdentityHashMap<>();
		if (!collect(root, renderType, cache, byType, meshes, faded)) {
			return byType.get(renderType) == REFUSED ? REFUSED : null;
		}

		boolean sorted = false;
		for (DisplayMesh mesh : meshes.values()) {
			for (int layer = 0; layer < mesh.layerCount(); layer++) sorted |= mesh.layerSorted(layer);
		}
		Plan plan = new Plan(ModelTree.build(
				root,
				part -> ((ModelPartAccessor) (Object) part).dro$children().values(),
				meshes::get), sorted);
		byType.put(renderType, plan);
		return plan;
	}

	// false when some part has no mesh yet or never will (null result), or the layer cannot be reproduced (REFUSED stored)
	private static boolean collect(
			ModelPart part, RenderType renderType, DisplayMeshCache cache, Map<RenderType, Plan> byType, Map<ModelPart, DisplayMesh> meshes,
			boolean faded) {
		if (!part.isEmpty()) {
			DisplayMeshKey key = new DisplayMeshKey.ModelPart(part, renderType, null, faded);
			DisplayMesh mesh = cache.get(key, (stack, buffers) -> {
				VertexConsumer target = buffers.getBuffer(renderType);
				((ModelPartAccessor) (Object) part).dro$compile(
						stack.last(), target, CapturedBlockModel.CAPTURE_LIGHT, OverlayTexture.NO_OVERLAY, -1);
				return true;
			});
			if (mesh == null) {
				cache.countFallback(key);
				return false;
			}
			for (int layer = 0; layer < mesh.layerCount(); layer++) {
				boolean glint = renderType == RenderCompat.armorGlintPass() && mesh.layerInfo(layer).separateGlint();
				if (!glint && !mesh.layerInfo(layer).isPlainEntityLayer()) {
					cache.countSkip("model: layer needs more than the plain entity shader", mesh.layerInfo(layer).describePipeline());
					byType.put(renderType, REFUSED);
					return false;
				}
			}
			meshes.put(part, mesh);
		}
		for (ModelPart child : ((ModelPartAccessor) (Object) part).dro$children().values()) {
			if (!collect(child, renderType, cache, byType, meshes, faded)) return false;
		}
		return true;
	}
}
*///?}
