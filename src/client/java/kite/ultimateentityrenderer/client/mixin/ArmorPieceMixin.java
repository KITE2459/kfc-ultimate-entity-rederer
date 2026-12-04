package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Notes the armour pieces whose trim our draw order would get wrong, for PartModelInstancing to leave to vanilla.
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorPieceMixin {
	@Inject(method = "renderArmorPiece", at = @At("HEAD"), require = 0)
	private void dro$enter(PoseStack poseStack, MultiBufferSource source, ItemStack stack, EquipmentSlot slot, int light,
			HumanoidModel<?> model, CallbackInfo ci) {
		PartModelInstancing.armorPiece(stack);
	}

	@Inject(method = "renderArmorPiece", at = @At("RETURN"), require = 0)
	private void dro$leave(CallbackInfo ci) {
		PartModelInstancing.armorPiece(null);
	}
}
*///?} else if >=1.21 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Notes the armour pieces whose trim our draw order would get wrong, for PartModelInstancing to leave to vanilla.
@Mixin(HumanoidArmorLayer.class)
public abstract class ArmorPieceMixin {
	@Inject(method = "renderArmorPiece", at = @At("HEAD"), require = 0)
	private void dro$enter(PoseStack poseStack, MultiBufferSource source, LivingEntity entity, EquipmentSlot slot, int light,
			HumanoidModel<?> model, CallbackInfo ci) {
		PartModelInstancing.armorPiece(entity.getItemBySlot(slot));
	}

	@Inject(method = "renderArmorPiece", at = @At("RETURN"), require = 0)
	private void dro$leave(CallbackInfo ci) {
		PartModelInstancing.armorPiece(null);
	}
}
*///?}
