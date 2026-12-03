package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Notes armour whose glint is a pass of its own. Before 26.3 a piece with one layer and no trim has its glint
 * instanced with it; with more, the later layers cover the glint, which our draw order does not do, so it stays
 * vanilla. On 26.3 only trimmed pieces have such a pass (the others glint inside their own shader).
 */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentGlintMixin {
	// the overload with the body; by name alone Mixin would take the short one that only forwards to it
	//? if >=1.21.11 {
	private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";
	//?} else {
	/*private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/ResourceLocation;II)V";
	*///?}

	@Shadow
	@Final
	private EquipmentAssetManager equipmentAssets;

	@WrapOperation(method = DRO$RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean dro$noteGlintPass(ItemStack stack, Operation<Boolean> original,
			EquipmentClientInfo.LayerType type, ResourceKey<EquipmentAsset> asset) {
		boolean foil = original.call(stack);
		boolean trimmed = stack.has(DataComponents.TRIM);
		//? if >=26.3 {
		EntityModelInstancing.glintPassFollows = foil && trimmed;
		//?} else {
		/*boolean follows = foil && !trimmed && equipmentAssets.get(asset).getLayers(type).size() == 1;
		EntityModelInstancing.armorGlint = follows;
		EntityModelInstancing.glintPassFollows = foil && !follows;
		*///?}
		return foil;
	}

	@Inject(method = DRO$RENDER, at = @At("RETURN"))
	private void dro$done(CallbackInfo ci) {
		EntityModelInstancing.endArmor();
	}
}
//?}
