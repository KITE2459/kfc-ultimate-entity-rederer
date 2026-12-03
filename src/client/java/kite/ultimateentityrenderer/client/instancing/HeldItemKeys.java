package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.4 {

//? if >=26.1 {
import it.unimi.dsi.fastutil.ints.IntList;
//?}
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import kite.ultimateentityrenderer.client.mixin.ItemStackRenderStateAccessor;
import kite.ultimateentityrenderer.client.mixin.LayerRenderStateAccessor;
import net.minecraft.client.renderer.item.ItemStackRenderState;
//? if >=26.1 {
import net.minecraft.client.resources.model.cuboid.ItemTransform;
//?} else {
/*import net.minecraft.client.renderer.block.model.ItemTransform;
*///?}
import org.joml.Matrix4f;

/**
 * The mesh key of a hand-held item, built from the model the render state resolved to rather than from
 * the stack. Which geometry a held item draws depends on its holder - a bow's pull stage, a raised
 * shield - so two stacks that look the same to a key built from the stack can draw differently. What
 * the resolved layers hold cannot lie: the quads (one shared instance per model variant), their
 * transforms and tints.
 *
 * <p>Items with a renderer of their own (heads, shields, banners) are included: the renderer is one
 * shared object per item model and the per-stack data it draws from is compared by value. Of the enchant
 * glints only 26.3's plain one is included.
 *
 * <p>An item is held for many frames without changing, so the caller hands back the key it got last
 * time: when the state still matches it, that same key is returned and nothing is built or hashed.
 */
public final class HeldItemKeys {
	private HeldItemKeys() {
	}

	/**
	 * @param previous the key this state produced last time, or null
	 * @return the key, or null when this item is not one to instance
	 */
	public static DisplayMeshKey derive(ItemStackRenderState state, DisplayMeshKey previous) {
		ItemStackRenderStateAccessor access = (ItemStackRenderStateAccessor) (Object) state;
		//? if >=1.21.6 {
		return derive(access, access.dro$layers(), ItemEntityKeys.animated(state), previous);
		//?} else {
		/*// ponytail: 1.21.4/1.21.5 have no animated flag; a model that changes (a compass in a hand) resolves to other
		// layers, so it gets another key rather than freezing, at the cost of a build per change.
		return derive(access, access.dro$layers(), false, previous);
		*///?}
	}

	private static final Matrix4f NO_LOCAL = new Matrix4f();

	// ponytail: before 26.1 a layer has no local transform and no per-layer type in the key; layers that
	// share quads but differ in render type would share a mesh. Add the render type if one ever does.
	static Matrix4f localOf(LayerRenderStateAccessor layer) {
		//? if >=26.1 {
		return layer.dro$localTransform();
		//?} else {
		/*return NO_LOCAL;
		*///?}
	}

	// 1.21.4 has no transform on the layer: it is the model's own, and the model is already in the key.
	static ItemTransform transformOf(LayerRenderStateAccessor layer) {
		//? if >=1.21.5 {
		return layer.dro$itemTransform();
		//?} else {
		/*return null;
		*///?}
	}

	static int[] tintsOf(LayerRenderStateAccessor layer) {
		//? if >=26.1 {
		IntList tints = layer.dro$tintLayers();
		return tints == null ? new int[0] : tints.toIntArray();
		//?} else {
		/*int[] tints = layer.dro$tintLayers();
		return tints == null ? new int[0] : tints;
		*///?}
	}

	/**
	 * The same, on the accessors alone: {@code layers} holds the state's layers, each of which is a
	 * {@link LayerRenderStateAccessor} (the mixin makes the real layer class one).
	 */
	public static DisplayMeshKey derive(
			ItemStackRenderStateAccessor access, Object[] layers, boolean animated, DisplayMeshKey previous) {
		if (animated) return null;

		int count = access.dro$activeLayerCount();
		if (count == 0) return null;

		if (previous instanceof DisplayMeshKey.Held held && matches(held, access, layers, count)) return held;

		List<LayerKey> keys = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			LayerRenderStateAccessor layer = (LayerRenderStateAccessor) layers[i];
			// The glint that stays vanilla: see CapturingSubmitNodeCollector#submitItem.
			//? if >=1.21.9 {
			if (layer.dro$foilType() == ItemStackRenderState.FoilType.SPECIAL) return null;
			//?} else {
			/*if (layer.dro$foilType() != ItemStackRenderState.FoilType.NONE) return null;
			*///?}

			keys.add(new LayerKey(
					layer.dro$quads(),
					transformOf(layer),
					// The state reuses this matrix, so the key has to own a copy.
					new Matrix4f(localOf(layer)),
					tintsOf(layer),
					layer.dro$specialRenderer(),
					layer.dro$specialArgument(),
					layer.dro$foilType()));
		}
		return DisplayMeshKey.Held.of(access.dro$displayContext(), List.copyOf(keys));
	}

	/** Whether a fresh key for this state would equal {@code held}, decided without building one. */
	private static boolean matches(DisplayMeshKey.Held held, ItemStackRenderStateAccessor access, Object[] layers, int count) {
		if (held.context() != access.dro$displayContext() || held.layers().size() != count) return false;
		for (int i = 0; i < count; i++) {
			if (!held.layers().get(i).matches((LayerRenderStateAccessor) layers[i])) return false;
		}
		return true;
	}

	/**
	 * One layer's identity. The quads and the special renderer are compared by identity: each is one
	 * shared object per model variant. From 1.21.5 to 26.2 the quads are a list the layer state owns and
	 * refills, so there the key copies it and compares the quads in it, again by identity.
	 */
	public static final class LayerKey {
		private final Object quads;
		private final ItemTransform transform;
		private final Matrix4f local;
		private final int[] tints;
		/** A special model's renderer, one shared object per item model, and the per-stack data it draws from. */
		private final Object special;
		private final Object argument;
		private final Object foil;
		private final int hash;

		LayerKey(Object quads, ItemTransform transform, Matrix4f local, int[] tints, Object special, Object argument, Object foil) {
			this.foil = foil;
			this.quads = keep(quads);
			this.transform = transform;
			this.local = local;
			this.tints = tints;
			this.special = special;
			this.argument = argument;

			int hash = quadsHash(quads);
			hash = hash * 31 + Objects.hashCode(transform);
			hash = hash * 31 + local.hashCode();
			hash = hash * 31 + Arrays.hashCode(tints);
			hash = hash * 31 + System.identityHashCode(special);
			this.hash = (hash * 31 + Objects.hashCode(argument)) * 31 + Objects.hashCode(foil);
		}

		//? if >=1.21.5 && <26.3 {
		/*private static Object keep(Object quads) {
			return List.copyOf((List<?>) quads);
		}

		private static boolean sameQuads(Object kept, Object live) {
			List<?> a = (List<?>) kept;
			List<?> b = (List<?>) live;
			if (a.size() != b.size()) return false;
			for (int i = 0; i < a.size(); i++) {
				if (a.get(i) != b.get(i)) return false;
			}
			return true;
		}

		private static int quadsHash(Object quads) {
			int hash = 1;
			for (Object quad : (List<?>) quads) hash = hash * 31 + System.identityHashCode(quad);
			return hash;
		}
		*///?} else {
		private static Object keep(Object quads) {
			return quads;
		}

		private static boolean sameQuads(Object kept, Object live) {
			return kept == live;
		}

		private static int quadsHash(Object quads) {
			return System.identityHashCode(quads);
		}
		//?}

		/** Whether a key built from this live layer would equal this one. */
		boolean matches(LayerRenderStateAccessor layer) {
			if (layer.dro$foilType() != foil) return false;
			if (!sameQuads(quads, layer.dro$quads())
					|| layer.dro$specialRenderer() != special
					|| !Objects.equals(transformOf(layer), transform)
					|| !localOf(layer).equals(local)
					|| !Objects.equals(layer.dro$specialArgument(), argument)) {
				return false;
			}

			return Arrays.equals(tintsOf(layer), tints);
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof LayerKey key
					&& key.hash == hash
					&& sameQuads(quads, key.quads)
					&& Objects.equals(key.transform, transform)
					&& key.local.equals(local)
					&& Arrays.equals(key.tints, tints)
					&& key.special == special
					&& key.foil == foil
					&& Objects.equals(key.argument, argument);
		}

		@Override
		public int hashCode() {
			return hash;
		}
	}
}
//?}
