package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.duck.DroStaticState;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.DisplayEntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// DisplayStaticMixin for 1.21.2 - 1.21.8, where a display renderer draws at once instead of submitting.
@Mixin(DisplayRenderer.class)
public abstract class DisplayStaticImmediateMixin {
	@Unique
	private static final String RENDER = "render(Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Shadow
	protected abstract boolean affectedByCulling(Display entity);

	@Shadow
	protected abstract AABB getBoundingBoxForCulling(Display entity);

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Display;Lnet/minecraft/client/renderer/entity/state/DisplayEntityRenderState;F)V",
			at = @At("RETURN"))
	private void dro$whose(Display entity, DisplayEntityRenderState state, float partialTicks, CallbackInfo ci) {
		((DroStaticState) state).dro$set(entity, StaticDisplays.eligible(entity, state));
	}

	@Inject(
			method = RENDER,
			at = @At("HEAD"))
	private void dro$recordBegin(
			DisplayEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		StaticDisplays.begin(state);
	}

	@Inject(
			method = RENDER,
			at = @At("RETURN"))
	private void dro$recordEnd(
			DisplayEntityRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (((DroStaticState) state).dro$entity() == null) return;
		if (!StaticDisplays.recordingValid()) {
			StaticDisplays.abort(state);
			return;
		}
		Display entity = ((DroStaticState) state).dro$entity();
		// What vanilla's visibility test uses, taken the way it takes it (the renderer's own methods, ours included).
		AABB box = null;
		if (affectedByCulling(entity)) {
			box = getBoundingBoxForCulling(entity).inflate(0.5);
			if (box.hasNaN() || box.getSize() == 0.0) {
				box = new AABB(entity.getX() - 2.0, entity.getY() - 2.0, entity.getZ() - 2.0, entity.getX() + 2.0, entity.getY() + 2.0, entity.getZ() + 2.0);
			}
		}
		StaticDisplays.commit(state, box);
	}
}
*///?}
