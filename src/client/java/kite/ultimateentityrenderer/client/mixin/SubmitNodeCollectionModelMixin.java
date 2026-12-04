package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.duck.DroOrderedSubmits;
import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollection;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
//? if >=26.3 {
import net.minecraft.client.renderer.texture.UvMapping;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Where a model is submitted: instead of storing it for the feature renderer, which would animate it and
 * write its vertices later in the frame, hand it to {@link EntityModelInstancing}. When that declines,
 * the call goes on untouched.
 */
@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionModelMixin implements DroOrderedSubmits {

	@Unique
	private int dro$order;

	@Override
	public void dro$setOrder(int order) {
		dro$order = order;
	}

	//? if >=26.3 {
	@Inject(
			method = "submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
					+ "Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V",
			at = @At("HEAD"),
			cancellable = true)
	//?} else if >=1.21.11 {
	/*@Inject(
			method = "submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
					+ "Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;I"
					+ "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
			at = @At("HEAD"),
			cancellable = true)
	*///?} else {
	/*@Inject(
			method = "submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
					+ "Lnet/minecraft/client/renderer/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;I"
					+ "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
			at = @At("HEAD"),
			cancellable = true)
	*///?}
	@SuppressWarnings("unchecked")
	private void dro$instanceModel(
			Model<?> model,
			Object state,
			PoseStack poseStack,
			RenderType renderType,
			int lightCoords,
			int overlayCoords,
			int tintedColor,
			//? if >=26.3 {
			UvMapping uvMapping,
			int outlineColor,
			CallbackInfo ci) {
			//?} else {
			/*net.minecraft.client.renderer.texture.TextureAtlasSprite uvMapping,
			int outlineColor,
			net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
			CallbackInfo ci) {
		// The block-breaking overlay is drawn from the model submit itself on these versions.
		if (crumblingOverlay != null) return;
		*///?}
		if (EntityModelInstancing.tryInstance(
				model, state, poseStack, renderType, lightCoords, overlayCoords, tintedColor, uvMapping, outlineColor,
				dro$order)) {
			ci.cancel();
			// A glowing model: the body is ours, the outline vanilla's. From 26.2 a submit of an outline type
			// writes the outline and nothing else. Earlier versions never get here with an outline colour.
			RenderType outline = outlineColor == 0 ? null : renderType.outline().orElse(null);
			if (outline == null) return;
			//? if >=26.3 {
			((SubmitNodeCollection) (Object) this).submitModel((Model<Object>) model, state, poseStack, outline,
					lightCoords, overlayCoords, tintedColor, uvMapping, outlineColor);
			//?} else if >=26.2 {
			/*((SubmitNodeCollection) (Object) this).submitModel((Model<Object>) model, state, poseStack, outline,
					lightCoords, overlayCoords, tintedColor, uvMapping, outlineColor, null);
			*///?}
		}
	}
}
//?}
