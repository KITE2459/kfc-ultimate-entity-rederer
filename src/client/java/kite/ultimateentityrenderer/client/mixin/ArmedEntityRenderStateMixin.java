package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.4 {

import kite.ultimateentityrenderer.client.duck.DroHeldItem;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the two hand item states of an armed entity (players, humanoid mobs) as held items. First-person
 * hands resolve their items on a different path and are never marked, which matters: they are drawn
 * with their own projection.
 */
@Mixin(ArmedEntityRenderState.class)
public abstract class ArmedEntityRenderStateMixin {

	//? if >=1.21.11 {
	@Inject(
			method = "extractArmedEntityRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemModelResolver;F)V",
			at = @At("RETURN"))
	private static void dro$markHands(
			LivingEntity entity, ArmedEntityRenderState state, ItemModelResolver resolver, float partialTicks, CallbackInfo ci) {
		((DroHeldItem) state.rightHandItemState).dro$markHeld();
		((DroHeldItem) state.leftHandItemState).dro$markHeld();
	}
	//?} else {
	/*// 1.21.4 to 1.21.10: no partial tick on this method, and the states are called rightHandItem/leftHandItem.
	@Inject(
			method = "extractArmedEntityRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/ArmedEntityRenderState;Lnet/minecraft/client/renderer/item/ItemModelResolver;)V",
			at = @At("RETURN"))
	private static void dro$markHands(
			LivingEntity entity, ArmedEntityRenderState state, ItemModelResolver resolver, CallbackInfo ci) {
		((DroHeldItem) state.rightHandItem).dro$markHeld();
		((DroHeldItem) state.leftHandItem).dro$markHeld();
	}
	*///?}
}
//?}
