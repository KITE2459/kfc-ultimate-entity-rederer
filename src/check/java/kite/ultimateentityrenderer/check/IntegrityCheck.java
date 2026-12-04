package kite.ultimateentityrenderer.check;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import kite.ultimateentityrenderer.client.instancing.DisplayMeshKey;
import kite.ultimateentityrenderer.client.instancing.DrawOrder;
import kite.ultimateentityrenderer.client.instancing.HeldItemKeys;
import kite.ultimateentityrenderer.client.instancing.ModelTree;
import kite.ultimateentityrenderer.client.mixin.ItemStackRenderStateAccessor;
import kite.ultimateentityrenderer.client.mixin.LayerRenderStateAccessor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Checks that the allocation-free rewrites give the same results as the code they replaced (1.4.6), by
 * running each against a copy of the old algorithm on random input. Not shipped in the jar; run with
 * {@code ./gradlew integrityCheck}. It covers the logic that can run without a game: the order draws
 * are issued in, the walk over a model's parts, and the key of a held item. It cannot cover what needs
 * a renderer - the instance bytes reaching the GPU - which those three feed but do not change.
 */
public final class IntegrityCheck {
	private static int checks;

	public static void main(String[] args) {
		long seed = args.length > 0 ? Long.parseLong(args[0]) : 20261113L;
		Random random = new Random(seed);

		drawOrder(random);
		modelWalk(random);
		heldKeys(random);

		System.out.println("integrity check passed: " + checks + " comparisons, seed " + seed);
	}

	private static void check(boolean condition, String what) {
		checks++;
		if (!condition) throw new AssertionError(what);
	}

	// ------------------------------------------------------------------ draw order

	private record OldDraw(int index, int pipelineId, int textureId) {
	}

	/** The 1.4.6 ordering: ids from identity maps by first appearance, a stable sort of the opaque list. */
	private static int[] oldOrder(Object[] pipelines, Object[] textures, int[] phases, boolean[] skipped) {
		List<OldDraw> opaque = new ArrayList<>();
		List<OldDraw> blended = new ArrayList<>();
		List<OldDraw> noDepth = new ArrayList<>();
		Map<Object, Integer> pipelineIds = new IdentityHashMap<>();
		Map<Object, Integer> textureIds = new IdentityHashMap<>();

		for (int i = 0; i < pipelines.length; i++) {
			if (skipped[i]) continue;
			int pipelineId = pipelineIds.computeIfAbsent(pipelines[i], p -> pipelineIds.size());
			int textureId = textureIds.computeIfAbsent(textures[i], t -> textureIds.size());
			OldDraw draw = new OldDraw(i, pipelineId, textureId);
			(phases[i] == DrawOrder.PHASE_OPAQUE ? opaque : phases[i] == DrawOrder.PHASE_BLENDED ? blended : noDepth).add(draw);
		}
		opaque.sort(Comparator.<OldDraw>comparingInt(OldDraw::pipelineId).thenComparingInt(OldDraw::textureId));

		List<OldDraw> all = new ArrayList<>(opaque);
		all.addAll(blended);
		all.addAll(noDepth);
		return all.stream().mapToInt(OldDraw::index).toArray();
	}

	private static int[] newOrder(
			Object[] pipelines, Object[] textures, int[] phases, boolean[] skipped, DrawOrder.Ids pipelineIds, DrawOrder.Ids textureIds) {
		pipelineIds.clear();
		textureIds.clear();
		long[] keys = new long[pipelines.length];
		int count = 0;
		for (int i = 0; i < pipelines.length; i++) {
			if (skipped[i]) continue;
			keys[count++] = DrawOrder.key(phases[i], 0, pipelineIds.idOf(pipelines[i]), textureIds.idOf(textures[i]), i);
		}
		DrawOrder.sort(keys, count);
		int[] order = new int[count];
		for (int d = 0; d < count; d++) order[d] = DrawOrder.indexOf(keys[d]);
		return order;
	}

	private static void drawOrder(Random random) {
		// A later submit order is drawn later, however its pipeline and texture are numbered.
		check(DrawOrder.key(DrawOrder.PHASE_OPAQUE, 0, 900, 900, 9) < DrawOrder.key(DrawOrder.PHASE_OPAQUE, 1, 0, 0, 0), "layer order");
		check(DrawOrder.key(DrawOrder.PHASE_OPAQUE, 7, 0, 0, 0) < DrawOrder.key(DrawOrder.PHASE_BLENDED, 0, 0, 0, 0), "phase first");
		// Reused across cases on purpose, as the manager reuses them across frames.
		DrawOrder.Ids pipelineIds = new DrawOrder.Ids();
		DrawOrder.Ids textureIds = new DrawOrder.Ids();

		for (int round = 0; round < 4000; round++) {
			int count = round < 20 ? round : random.nextInt(400);
			Object[] pipelinePool = pool(1 + random.nextInt(12));
			Object[] texturePool = pool(1 + random.nextInt(40));

			Object[] pipelines = new Object[count];
			Object[] textures = new Object[count];
			int[] phases = new int[count];
			boolean[] skipped = new boolean[count];
			for (int i = 0; i < count; i++) {
				pipelines[i] = pipelinePool[random.nextInt(pipelinePool.length)];
				textures[i] = texturePool[random.nextInt(texturePool.length)];
				phases[i] = random.nextInt(10) < 7 ? DrawOrder.PHASE_OPAQUE : 1 + random.nextInt(2);
				skipped[i] = random.nextInt(12) == 0;
			}

			check(Arrays.equals(oldOrder(pipelines, textures, phases, skipped),
					newOrder(pipelines, textures, phases, skipped, pipelineIds, textureIds)), "draw order differs, round " + round);
		}
	}

	private static Object[] pool(int size) {
		Object[] pool = new Object[size];
		for (int i = 0; i < size; i++) pool[i] = new Object();
		return pool;
	}

	// ------------------------------------------------------------------ model part walk

	private record Emitted(Object payload, Matrix4f pose, Matrix3f normal) {
	}

	/** The 1.4.6 walk: recursion over the live child maps, the mesh looked up per part. */
	private static void oldWalk(
			ModelPart part, Map<ModelPart, Object> meshes, Map<ModelPart, Map<String, ModelPart>> childMaps, PoseStack stack, List<Emitted> out) {
		if (!part.visible) return;

		Object mesh = meshes.get(part);
		Map<String, ModelPart> children = childMaps.get(part);
		if (mesh == null && children.isEmpty()) return;

		stack.pushPose();
		part.translateAndRotate(stack);
		if (mesh != null && !part.skipDraw) {
			out.add(new Emitted(mesh, new Matrix4f(stack.last().pose()), new Matrix3f(stack.last().normal())));
		}
		for (ModelPart child : children.values()) {
			oldWalk(child, meshes, childMaps, stack, out);
		}
		stack.popPose();
	}

	private static ModelPart randomTree(
			Random random, int depth, Map<ModelPart, Object> meshes, Map<ModelPart, Map<String, ModelPart>> childMaps, List<ModelPart> all) {
		Map<String, ModelPart> children = new LinkedHashMap<>();
		int count = depth >= 4 ? 0 : random.nextInt(4);
		for (int i = 0; i < count; i++) {
			children.put("part" + i, randomTree(random, depth + 1, meshes, childMaps, all));
		}
		ModelPart part = new ModelPart(List.of(), children);
		childMaps.put(part, children);
		if (random.nextInt(3) != 0) meshes.put(part, new Object());
		all.add(part);
		return part;
	}

	private static void randomPose(Random random, ModelPart part) {
		part.x = random.nextFloat() * 32 - 16;
		part.y = random.nextFloat() * 32 - 16;
		part.z = random.nextFloat() * 32 - 16;
		// Zero is a branch of its own in translateAndRotate, so make sure it happens.
		boolean rotated = random.nextInt(4) != 0;
		part.xRot = rotated ? random.nextFloat() * 6 - 3 : 0;
		part.yRot = rotated ? random.nextFloat() * 6 - 3 : 0;
		part.zRot = rotated ? random.nextFloat() * 6 - 3 : 0;
		boolean scaled = random.nextInt(4) == 0;
		part.xScale = scaled ? random.nextFloat() * 2 - 0.5F : 1;
		part.yScale = scaled ? random.nextFloat() * 2 - 0.5F : 1;
		part.zScale = scaled ? random.nextFloat() * 2 - 0.5F : 1;
		part.visible = random.nextInt(6) != 0;
		part.skipDraw = random.nextInt(6) == 0;
	}

	private static void modelWalk(Random random) {
		PoseStack oldStack = new PoseStack();
		// Reused across models and frames on purpose, as the real walk reuses its scratch stack.
		PoseStack newStack = new PoseStack();

		for (int model = 0; model < 400; model++) {
			Map<ModelPart, Object> meshes = new IdentityHashMap<>();
			Map<ModelPart, Map<String, ModelPart>> childMaps = new IdentityHashMap<>();
			List<ModelPart> all = new ArrayList<>();
			ModelPart root = randomTree(random, 0, meshes, childMaps, all);

			// Built once per model, like a plan; the frames below change only the live parts.
			ModelTree.Node tree = ModelTree.build(root, part -> childMaps.get(part).values(), meshes::get);

			for (int frame = 0; frame < 25; frame++) {
				for (ModelPart part : all) randomPose(random, part);

				PoseStack base = new PoseStack();
				base.translate(random.nextFloat() * 100, random.nextFloat() * 100, random.nextFloat() * 100);
				base.rotate(new org.joml.Quaternionf().rotationXYZ(random.nextFloat(), random.nextFloat(), random.nextFloat()));
				base.scale(-1.0F, -1.0F, 1.0F);

				List<Emitted> expected = new ArrayList<>();
				oldStack.last().set(base.last());
				oldWalk(root, meshes, childMaps, oldStack, expected);

				List<Emitted> actual = new ArrayList<>();
				newStack.last().set(base.last());
				ModelTree.walk(tree, newStack,
						(payload, pose) -> actual.add(new Emitted(payload, new Matrix4f(pose.pose()), new Matrix3f(pose.normal()))));

				check(expected.size() == actual.size(), "part count differs, model " + model + " frame " + frame);
				for (int i = 0; i < expected.size(); i++) {
					Emitted e = expected.get(i);
					Emitted a = actual.get(i);
					check(e.payload() == a.payload(), "part order differs, model " + model + " frame " + frame);
					// Exact, not within a tolerance: the same operations in the same order give the same bits.
					check(e.pose().equals(a.pose()) && e.normal().equals(a.normal()), "matrix differs, model " + model + " frame " + frame);
				}
			}
		}
	}

	// ------------------------------------------------------------------ held item keys

	/** A stand-in for one layer of an item render state; the real class gets this interface from the mixin. */
	private static final class FakeLayer implements LayerRenderStateAccessor {
		ItemQuads quads;
		ItemTransform transform;
		final Matrix4f local = new Matrix4f();
		ItemStackRenderState.FoilType foil = ItemStackRenderState.FoilType.NONE;
		IntList tints;
		SpecialModelRenderer<Object> special;
		Object argument;

		@Override
		public ItemQuads dro$quads() {
			return quads;
		}

		@Override
		public ItemTransform dro$itemTransform() {
			return transform;
		}

		@Override
		public Matrix4f dro$localTransform() {
			return local;
		}

		@Override
		public ItemStackRenderState.FoilType dro$foilType() {
			return foil;
		}

		@Override
		public IntList dro$tintLayers() {
			return tints;
		}

		@Override
		public SpecialModelRenderer<Object> dro$specialRenderer() {
			return special;
		}

		@Override
		public Object dro$specialArgument() {
			return argument;
		}
	}

	private static final class FakeState implements ItemStackRenderStateAccessor {
		final FakeLayer[] layers = {new FakeLayer(), new FakeLayer(), new FakeLayer()};
		int count;
		ItemDisplayContext context = ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
		boolean animated;

		@Override
		public ItemStackRenderState.LayerRenderState[] dro$layers() {
			throw new UnsupportedOperationException("the check passes the layers directly");
		}

		@Override
		public int dro$activeLayerCount() {
			return count;
		}

		@Override
		public ItemDisplayContext dro$displayContext() {
			return context;
		}
	}

	/** What a 1.4.6 key was made of, as plain values: two states shared a mesh exactly when these were equal. */
	private record OldLayer(int quadsIdentity, ItemTransform transform, Matrix4f local, List<Integer> tints, int specialIdentity, Object argument,
			ItemStackRenderState.FoilType foil) {
	}

	private record OldKey(ItemDisplayContext context, List<OldLayer> layers) {
	}

	/** The 1.4.6 derivation, except that the plain glint is part of the key now instead of ruling one out. */
	private static OldKey oldKey(FakeState state) {
		if (state.animated || state.count == 0) return null;
		List<OldLayer> layers = new ArrayList<>();
		for (int i = 0; i < state.count; i++) {
			FakeLayer layer = state.layers[i];
			if (layer.foil == ItemStackRenderState.FoilType.SPECIAL) return null;
			layers.add(new OldLayer(
					System.identityHashCode(layer.quads),
					layer.transform,
					new Matrix4f(layer.local),
					layer.tints == null ? List.of() : new ArrayList<>(layer.tints),
					System.identityHashCode(layer.special),
					layer.argument,
					layer.foil));
		}
		return new OldKey(state.context, layers);
	}

	@SuppressWarnings("unchecked")
	private static SpecialModelRenderer<Object> fakeRenderer() {
		return (SpecialModelRenderer<Object>) Proxy.newProxyInstance(
				IntegrityCheck.class.getClassLoader(), new Class<?>[] {SpecialModelRenderer.class}, (proxy, method, arguments) -> {
					// Only identity matters; Proxy routes Object's methods here too.
					return switch (method.getName()) {
						case "hashCode" -> System.identityHashCode(proxy);
						case "equals" -> proxy == arguments[0];
						case "toString" -> "fake renderer";
						default -> null;
					};
				});
	}

	private static void heldKeys(Random random) {
		ItemQuads[] quadsPool = new ItemQuads[4];
		// Equal by value, distinct by identity: the key must tell them apart, as 1.4.6 did.
		for (int i = 0; i < quadsPool.length; i++) quadsPool[i] = new ItemQuads(List.of(), List.of(), List.of());
		ItemTransform[] transforms = {
				ItemTransform.NO_TRANSFORM,
				new ItemTransform(new Vector3f(1, 2, 3), new Vector3f(), new Vector3f(1, 1, 1)),
				// Equal by value to the one above, a different object: these must count as the same.
				new ItemTransform(new Vector3f(1, 2, 3), new Vector3f(), new Vector3f(1, 1, 1))};
		List<SpecialModelRenderer<Object>> renderers = Arrays.asList(null, fakeRenderer(), fakeRenderer());
		Object[] arguments = {null, "banner", new String("banner"), "shield"};
		ItemDisplayContext[] contexts = {ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ItemDisplayContext.THIRD_PERSON_LEFT_HAND};

		for (int run = 0; run < 300; run++) {
			FakeState state = new FakeState();
			for (FakeLayer layer : state.layers) {
				layer.quads = quadsPool[0];
				layer.transform = transforms[0];
			}
			state.count = 1;

			List<OldKey> oldKeys = new ArrayList<>();
			List<DisplayMeshKey> newKeys = new ArrayList<>();
			DisplayMeshKey previous = null;
			OldKey previousOld = null;

			for (int step = 0; step < 120; step++) {
				// Mostly nothing changes from one frame to the next; that is the case the cache is for.
				if (random.nextInt(3) == 0) {
					FakeLayer layer = state.layers[random.nextInt(state.layers.length)];
					switch (random.nextInt(11)) {
						case 0 -> layer.quads = quadsPool[random.nextInt(quadsPool.length)];
						case 1 -> layer.transform = transforms[random.nextInt(transforms.length)];
						case 2 -> layer.local.translate(random.nextInt(2), 0, 0);
						case 3 -> layer.foil = ItemStackRenderState.FoilType.values()[random.nextInt(3)];
						case 4 -> layer.tints = random.nextBoolean() ? null : new IntArrayList(new int[] {random.nextInt(3), random.nextInt(2)});
						case 5 -> layer.tints = new IntArrayList();
						case 6 -> layer.special = renderers.get(random.nextInt(renderers.size()));
						case 7 -> layer.argument = arguments[random.nextInt(arguments.length)];
						case 8 -> state.count = random.nextInt(state.layers.length + 1);
						case 9 -> state.context = contexts[random.nextInt(contexts.length)];
						default -> state.animated = random.nextInt(4) == 0;
					}
				}

				OldKey old = oldKey(state);
				DisplayMeshKey fresh = HeldItemKeys.derive(state, state.layers, state.animated, null);
				DisplayMeshKey cached = HeldItemKeys.derive(state, state.layers, state.animated, previous);

				check((old == null) == (fresh == null), "a key exists where 1.4.6 had none, or the reverse");
				check(Objects.equals(fresh, cached), "the cached key differs from a fresh one");
				if (fresh != null) check(fresh.hashCode() == cached.hashCode(), "equal keys with different hashes");
				// The point of the cache: an unchanged state gets the very same object back.
				if (old != null && old.equals(previousOld)) check(cached == previous, "an unchanged state built a new key");

				// Same grouping as 1.4.6: two states share a mesh now exactly when they did then.
				for (int earlier = 0; earlier < oldKeys.size(); earlier++) {
					check(Objects.equals(old, oldKeys.get(earlier)) == Objects.equals(cached, newKeys.get(earlier)),
							"two states group differently from 1.4.6");
				}
				oldKeys.add(old);
				newKeys.add(cached);
				previous = cached;
				previousOld = old;
			}
		}
	}

	private IntegrityCheck() {
	}
}
