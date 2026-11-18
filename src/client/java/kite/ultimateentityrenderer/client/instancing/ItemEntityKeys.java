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

	public static void tag(ItemStackRenderState item, ItemStack stack, ItemDisplayContext context) {
		// A model that animates or reads world state (a compass) cannot be baked: it would freeze.
		//? if >=1.21.6 {
		DisplayMeshKey key = item.isEmpty() || item.isAnimated() ? null : DisplayMeshKey.Item.of(stack, context);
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
