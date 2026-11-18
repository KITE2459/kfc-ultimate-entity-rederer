package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads what an item render state resolved to, so a held item's mesh key can be built from it. */
@Mixin(ItemStackRenderState.class)
public interface ItemStackRenderStateAccessor {
	@Accessor("layers")
	ItemStackRenderState.LayerRenderState[] dro$layers();

	@Accessor("activeLayerCount")
	int dro$activeLayerCount();

	@Accessor("displayContext")
	ItemDisplayContext dro$displayContext();
}
//?}
