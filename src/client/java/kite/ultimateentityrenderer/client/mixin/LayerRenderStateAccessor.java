package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import net.minecraft.client.renderer.item.ItemStackRenderState;
//? if >=26.1 {
import net.minecraft.client.resources.model.cuboid.ItemTransform;
//?} else {
/*import net.minecraft.client.renderer.block.model.ItemTransform;
*///?}
//? if >=26.3 {
import net.minecraft.client.resources.model.geometry.ItemQuads;
//?}
//? if >=26.1 {
import org.joml.Matrix4f;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** One layer of a resolved item model: the fields that decide what geometry it draws. */
@Mixin(ItemStackRenderState.LayerRenderState.class)
public interface LayerRenderStateAccessor {
	// An accessor must name the field type exactly; it changed in 26.3 and again before 26.1.
	//? if >=26.3 {
	@Accessor("quads")
	ItemQuads dro$quads();
	//?} else if >=26.1 {
	/*@Accessor("quads")
	java.util.List<net.minecraft.client.resources.model.geometry.BakedQuad> dro$quads();
	*///?} else if >=1.21.5 {
	/*@Accessor("quads")
	java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> dro$quads();
	*///?} else {
	/*// 1.21.4: the layer holds the baked model itself (one shared object per variant), which also carries the transform.
	@Accessor("model")
	net.minecraft.client.resources.model.BakedModel dro$quads();
	*///?}

	//? if >=26.1 {
	@Accessor("itemTransform")
	ItemTransform dro$itemTransform();

	@Accessor("localTransform")
	Matrix4f dro$localTransform();
	//?} else if >=1.21.5 {
	/*@Accessor("transform")
	ItemTransform dro$itemTransform();

	*///?}

	//? if >=1.21.11 && <26.1 {
	/*@Accessor("renderType")
	net.minecraft.client.renderer.rendertype.RenderType dro$renderType();
	*///?} else if >=1.21.4 && <26.1 {
	/*@Accessor("renderType")
	net.minecraft.client.renderer.RenderType dro$renderType();
	*///?}

	@Accessor("foilType")
	ItemStackRenderState.FoilType dro$foilType();

	//? if >=26.1 {
	@Accessor("tintLayers")
	it.unimi.dsi.fastutil.ints.IntList dro$tintLayers();
	//?} else {
	/*@Accessor("tintLayers")
	int[] dro$tintLayers();
	*///?}

	// Exactly the field's type: an accessor must match it.
	@Accessor("specialRenderer")
	net.minecraft.client.renderer.special.SpecialModelRenderer<Object> dro$specialRenderer();

	@Accessor("argumentForSpecialRendering")
	Object dro$specialArgument();
}
//?}
