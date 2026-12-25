package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import kite.ultimateentityrenderer.client.cull.DisplayCulling;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// DisplayStaticMixin for 1.21 and 1.21.1, where the display renderer is handed the entity itself.
@Mixin(DisplayRenderer.class)
public abstract class DisplayStaticLegacyMixin {
	@Unique
	private static final String RENDER = "render(Lnet/minecraft/world/entity/Display;FFLcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Inject(method = RENDER, at = @At("HEAD"))
	private void dro$recordBegin(
			Display entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		StaticDisplays.begin(entity, partialTicks);
	}

	@Inject(method = RENDER, at = @At("RETURN"))
	private void dro$recordEnd(
			Display entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!StaticDisplays.recordingValid()) {
			StaticDisplays.abort(entity);
			return;
		}
		// The box the culling tests use, see EntityRendererCullMixin.
		AABB box = null;
		if (DisplayCulling.shouldOverride(entity)) {
			box = DisplayCulling.computeBox(entity).inflate(0.5);
		} else if (!entity.noCulling) {
			box = entity.getBoundingBoxForCulling().inflate(0.5);
		}
		StaticDisplays.commit(entity, partialTicks, box);
	}
}
*///?}
