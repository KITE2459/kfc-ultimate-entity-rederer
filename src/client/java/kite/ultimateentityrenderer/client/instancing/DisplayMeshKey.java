package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;

import java.util.Map;

/**
 * Identifies a mesh. Two displays sharing a key share a mesh, and therefore a draw call.
 *
 * <p>A key must cover everything baked into the geometry and nothing that is carried per instance.
 * That is why text keys ignore colour and opacity: those are interpolated every frame and are
 * uploaded as the instance tint instead, so two signs with the same words batch together even when
 * they are fading at different rates.
 */
public sealed interface DisplayMeshKey {

	/** Block states are canonical singletons, so the record's identity comparison is exact. */
	record Block(BlockState state) implements DisplayMeshKey {

		private static final Map<BlockState, Block> CACHE = new Reference2ObjectOpenHashMap<>();

		/**
		 * Reuses the key instance for a given state. The render path looks a key up once per block
		 * display per frame, and allocating a fresh one each time is pure garbage - the state it
		 * wraps is a singleton, so the key can be too.
		 *
		 * <p>Render thread only, like everything else on this path.
		 */
		public static Block of(BlockState state) {
			return CACHE.computeIfAbsent(state, Block::new);
		}
	}

	/**
	 * {@code ItemStack} has no value equality and is mutable, so holding one in a hash key would be
	 * unsound. This pulls out the parts the item renderer actually varies on, all of which are
	 * immutable, which also makes the record's generated equality correct as written.
	 */
	record Item(
			net.minecraft.world.item.Item item,
			int count,
			DataComponentMap components,
			ItemDisplayContext context,
			long model) implements DisplayMeshKey {

		public static Item of(ItemStack stack, ItemDisplayContext context) {
			return new Item(stack.getItem(), stack.getCount(), stack.getComponents(), context, 0);
		}

		//? if >=1.21.6 {
		/** With what the stack resolved to, so a model that changes with the world gets a mesh per look. */
		public static Item of(ItemStack stack, ItemDisplayContext context,
				net.minecraft.client.renderer.item.ItemStackRenderState resolved) {
			return new Item(stack.getItem(), stack.getCount(), stack.getComponents(), context,
					((kite.ultimateentityrenderer.client.duck.DroModelIdentity) resolved).dro$modelIdentity());
		}
		//?}
	}

	/**
	 * One part of an entity model drawn with one render type and one UV mapping (null for none; armour
	 * trims use one to pick their sprite). All three are compared by identity: a model part is a mutable
	 * object with no value equality, and a render type and a mapping are each one shared instance, so
	 * identity is exact and cheap. Meshes holding these die with the cache on every reload,
	 * which is when the parts themselves are replaced.
	 */
	record ModelPart(
			net.minecraft.client.model.geom.ModelPart part,
			//? if >=1.21.11 {
			net.minecraft.client.renderer.rendertype.RenderType renderType,
			//?} else {
			/*net.minecraft.client.renderer.RenderType renderType,
			*///?}
			Object uvMapping,
			// Drawn with a tint alpha below 255: its blended layers have to go down the sorted draw.
			boolean faded) implements DisplayMeshKey {
		@Override
		public boolean equals(Object other) {
			return other instanceof ModelPart key
					&& key.part == part && key.renderType == renderType && key.uvMapping == uvMapping && key.faded == faded;
		}

		@Override
		public int hashCode() {
			return (System.identityHashCode(part) * 31 + System.identityHashCode(renderType)) * 31
					+ System.identityHashCode(uvMapping) + (faded ? 7 : 0);
		}
	}

	//? if >=1.21.4 {
	/**
	 * A hand-held item, keyed by the model it resolved to; see {@link HeldItemKeys}. The hash is worked
	 * out once when the key is made: the same key object is looked up every frame the item is held.
	 */
	record Held(net.minecraft.world.item.ItemDisplayContext context, java.util.List<HeldItemKeys.LayerKey> layers, int hash)
			implements DisplayMeshKey {
		static Held of(net.minecraft.world.item.ItemDisplayContext context, java.util.List<HeldItemKeys.LayerKey> layers) {
			return new Held(context, layers, context.hashCode() * 31 + layers.hashCode());
		}

		@Override
		public boolean equals(Object other) {
			return other == this
					|| other instanceof Held held && held.hash == hash && held.context == context && held.layers.equals(layers);
		}

		@Override
		public int hashCode() {
			return hash;
		}
	}
	//?}

	/**
	 * One block of a painting, for a painting whose blocks are lit differently. The segment's own light
	 * travels per instance; the geometry is that block's share of the picture, back and edges.
	 */
	//? if >=1.21.11 {
	record PaintingSegment(net.minecraft.resources.Identifier front, int width, int height, int index)
	//?} else {
	/*record PaintingSegment(net.minecraft.resources.ResourceLocation front, int width, int height, int index)
	*///?}
			implements DisplayMeshKey {
	}

	//? if >=1.21 && <1.21.4 {
	/*// A hand-held item before item render states (1.21 to 1.21.3): the stack as for a dropped item, plus the model
	// it resolved to for its holder (a bow's pull stage) and the hand, which mirrors the transform. The model is
	// one shared object per variant, so it is compared by identity.
	record HeldModel(Item item, Object model, boolean leftHand) implements DisplayMeshKey {
		@Override
		public boolean equals(Object other) {
			return other instanceof HeldModel key && key.model == model && key.leftHand == leftHand && key.item.equals(item);
		}

		@Override
		public int hashCode() {
			return (item.hashCode() * 31 + System.identityHashCode(model)) * 2 + (leftHand ? 1 : 0);
		}
	}
	*///?}

	/** The frame of an item frame: its block model, which differs only by glow and by holding a map. */
	record Frame(boolean glow, boolean map) implements DisplayMeshKey {
	}

	/**
	 * A painting's geometry: its picture and how many blocks it spans. Which way it faces is the pose,
	 * and the per-block light travels per instance (only uniformly lit paintings are instanced).
	 */
	//? if >=1.21.11 {
	record Painting(net.minecraft.resources.Identifier front, int width, int height) implements DisplayMeshKey {
	//?} else {
	/*record Painting(net.minecraft.resources.ResourceLocation front, int width, int height) implements DisplayMeshKey {
	*///?}
	}

	/**
	 * @param flags         the display flags that change geometry - alignment, shadow, see-through
	 * @param hasBackground whether a background quad exists at all
	 *
	 * <p>Colour and opacity are deliberately absent: they are interpolated per frame and travel as
	 * the instance tint. {@code hasBackground} has to be here though, because vanilla omits the
	 * background quad entirely when its alpha is zero. Without it, two displays with identical
	 * wording but different backgrounds would share a mesh and inherit whichever one was captured
	 * first - one of them silently losing or gaining a background.
	 */
	record TextContent(Component text, int lineWidth, byte flags, boolean hasBackground) implements DisplayMeshKey {
	}
}
//?}
