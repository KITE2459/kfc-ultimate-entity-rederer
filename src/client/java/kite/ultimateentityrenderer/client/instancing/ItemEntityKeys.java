package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.4 {

import kite.ultimateentityrenderer.client.duck.DroKeyHolder;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Tags an entity's item render state with its mesh key at extraction, the one place the stack is still
 * at hand. {@code ItemStackRenderStateMixin} instances whatever carries a key.
 *
 * <p>Widening instancing to another entity that draws an {@code ItemStackRenderState} is a call to
 * this from that renderer's extraction, and nothing else.
 */
public final class ItemEntityKeys {
	private ItemEntityKeys() {
	}

	//? if >=1.21.6 {
	/**
	 * Whether this state's model changes by itself, so a baked mesh would freeze it. Vanilla also calls every
	 * glinting item animated; on 26.3 the instanced shader scrolls that glint, so there it does not count.
	 */
	public static boolean animated(ItemStackRenderState item) {
		if (!item.isAnimated()) return false;
		//? if >=26.3 {
		var access = (kite.ultimateentityrenderer.client.mixin.ItemStackRenderStateAccessor) (Object) item;
		Object[] layers = access.dro$layers();
		for (int i = 0; i < access.dro$activeLayerCount(); i++) {
			var layer = (kite.ultimateentityrenderer.client.mixin.LayerRenderStateAccessor) layers[i];
			if (layer.dro$foilType() != ItemStackRenderState.FoilType.NONE) return false;
		}
		//?}
		return true;
	}
	//?}

	public static void tag(ItemStackRenderState item, ItemStack stack, ItemDisplayContext context) {
		// A model that animates or reads world state (a compass) cannot be baked: it would freeze.
		//? if >=1.21.6 {
		DisplayMeshKey key = item.isEmpty() || animated(item) ? null : DisplayMeshKey.Item.of(stack, context);
		//?} else {
		/*// ponytail: no animated flag before 1.21.6, so the items whose models read the world are listed.
		DisplayMeshKey key = item.isEmpty() || stack.hasFoil() || stack.is(net.minecraft.world.item.Items.CLOCK)
				|| stack.is(net.minecraft.world.item.Items.COMPASS) || stack.is(net.minecraft.world.item.Items.RECOVERY_COMPASS)
				? null
				: DisplayMeshKey.Item.of(stack, context);
		*///?}
		((DroKeyHolder) item).dro$setKey(key);
	}
}
//?}
