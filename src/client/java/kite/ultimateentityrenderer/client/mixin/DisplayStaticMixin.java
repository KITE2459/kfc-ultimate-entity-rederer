package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.duck.DroStaticState;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
//? if >=26.1 {
import net.minecraft.client.renderer.state.level.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?}
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The two ends of what {@link StaticDisplays} needs from a display renderer: who is being drawn, and what it drew. */
@Mixin(DisplayRenderer.class)
public abstract class DisplayStaticMixin {
	//? if >=26.1 {
	@Unique
	private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";
	//?} else {
	/*@Unique
	private static final String SUBMIT = "submit(Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/CameraRenderState;)V";
	*///?}

	@Shadow
	protected abstract boolean affectedByCulling(Display entity);

	//? if >=26.3 {
	@Shadow
	protected abstract AABB getBoundingBoxForCulling(Display entity, float partialTicks);
	//?} else {
	/*@Shadow
	protected abstract AABB getBoundingBoxForCulling(Display entity);
	*///?}

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Display;Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;F)V",
			at = @At("RETURN"))
	private void dro$whose(Display entity, DisplayEntityRenderState state, float partialTicks, CallbackInfo ci) {
		((DroStaticState) state).dro$set(entity, StaticDisplays.eligible(entity, state));
	}

	@Inject(
			method = SUBMIT,
			at = @At("HEAD"))
	private void dro$recordBegin(
			DisplayEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		StaticDisplays.begin(state);
	}

	@Inject(
			method = SUBMIT,
			at = @At("RETURN"))
	private void dro$recordEnd(
			DisplayEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
		if (((DroStaticState) state).dro$entity() == null) return;
		boolean animated = false;
		//? if >=26.3 {
		animated = kite.ultimateentityrenderer.client.compat.FormationKCompat.animates(state);
		//?}
		if (animated || !StaticDisplays.recordingValid()) {
			StaticDisplays.abort(state);
			return;
		}
		Display entity = ((DroStaticState) state).dro$entity();
		// What vanilla's visibility test uses, taken the way it takes it (the renderer's own methods, ours included).
		AABB box = null;
		if (affectedByCulling(entity)) {
			//? if >=26.3 {
			box = getBoundingBoxForCulling(entity, 0.0F).inflate(0.5);
			//?} else {
			/*box = getBoundingBoxForCulling(entity).inflate(0.5);
			*///?}
			if (box.hasNaN() || box.getSize() == 0.0) {
				box = new AABB(entity.getX() - 2.0, entity.getY() - 2.0, entity.getZ() - 2.0, entity.getX() + 2.0, entity.getY() + 2.0, entity.getZ() + 2.0);
			}
		}
		StaticDisplays.commit(state, box);
	}
}
//?}
