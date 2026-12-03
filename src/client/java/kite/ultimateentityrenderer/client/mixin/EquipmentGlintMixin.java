package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps armour vanilla-drawn when its glint is a pass of its own: every enchanted piece before 26.3, and on
 * 26.3 the trimmed ones (an untrimmed piece glints inside its own shader, which is instanced).
 */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentGlintMixin {
	// the overload with the body; by name alone Mixin would take the short one that only forwards to it
	//? if >=1.21.11 {
	private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";
	//?} else {
	/*private static final String DRO$RENDER = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/ResourceLocation;II)V";
	*///?}

	@WrapOperation(method = DRO$RENDER, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
	private boolean dro$noteGlintPass(ItemStack stack, Operation<Boolean> original) {
		boolean foil = original.call(stack);
		//? if >=26.3 {
		EntityModelInstancing.glintPassFollows = foil && stack.has(net.minecraft.core.component.DataComponents.TRIM);
		//?} else {
		/*EntityModelInstancing.glintPassFollows = foil;
		*///?}
		return foil;
	}

	@Inject(method = DRO$RENDER, at = @At("RETURN"))
	private void dro$done(CallbackInfo ci) {
		EntityModelInstancing.glintPassFollows = false;
	}
}
//?}
