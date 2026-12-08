package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
//? if >=26.3 {
import net.minecraft.core.component.DataComponents;
//?}
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes armour whose glint is a pass of its own. Before 26.3 vanilla draws it right after the first layer, so
 * that is where it is instanced. Its pass blends, so vanilla draws it after every opaque layer whatever the submit
 * order says: overlays and trims glint too, as ours do. On 26.3 only trimmed pieces have such a pass (the others
 * glint inside their own shader), and it stays vanilla.
 */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentGlintMixin {
	// the overload with the body; by name alone Mixin would take the short one that only forwards to it
	//? if >=26.4 {
	/*private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I";
	*///?} else if >=1.21.11 {
	private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";
	//?} else {
	/*private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/ResourceLocation;II)V";
	*///?}

	@WrapOperation(method = DRO$RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean dro$noteGlintPass(ItemStack stack, Operation<Boolean> original) {
		boolean foil = original.call(stack);
		//? if >=26.3 {
		EntityModelInstancing.glintPassFollows = foil && stack.has(DataComponents.TRIM);
		//?} else {
		/*EntityModelInstancing.armorGlint = foil;
		*///?}
		return foil;
	}

	@Inject(method = DRO$RENDER, at = @At("RETURN"))
	//? if >=26.4 {
	/*private void dro$done(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> ci) {
	*///?} else {
	private void dro$done(CallbackInfo ci) {
	//?}
		EntityModelInstancing.endArmor();
	}
}
//?}
