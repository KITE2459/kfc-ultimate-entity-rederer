package kite.ultimateentityrenderer.client.mixin;

//? if <1.21.2 {
/*import kite.ultimateentityrenderer.client.DroProfiler;
import kite.ultimateentityrenderer.client.cull.DisplayCulling;
import kite.ultimateentityrenderer.client.light.DisplayLightCache;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Culling and the light memo on 1.21 and 1.21.1, where the display renderer has no methods of its own
// for either: the frustum test and the light lookups all live in the base entity renderer. So the hooks
// sit there and act only when the entity is a display.
//
// On these versions a display with no size sets "ignore the camera frustum" on itself, and the base
// renderer then draws it without testing. The culling hook answers for such a display instead: the
// distance check vanilla makes first, then the frustum against the box this mod builds, padded by the
// same half block vanilla pads its own boxes with.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererCullMixin {

	@Inject(
			method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$cullDisplay(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		if (!(entity instanceof Display display)) return;

		long start = DroProfiler.begin();
		if (DisplayCulling.shouldOverride(display)) {
			cir.setReturnValue(entity.shouldRender(x, y, z) && frustum.isVisible(DisplayCulling.computeBox(display).inflate(0.5)));
		}
		DroProfiler.end(DroProfiler.Section.CULLING, start);
	}

	@Inject(
			method = "getBlockLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$blockLightFromCache(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (!(entity instanceof Display display) || DisplayLightCache.shouldBypass(display)) return;

		int cached = DisplayLightCache.getBlockLight(display, pos);
		if (DisplayLightCache.isCached(cached)) {
			cir.setReturnValue(cached);
		}
	}

	@Inject(
			method = "getBlockLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"))
	private void dro$storeBlockLight(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (!(entity instanceof Display display) || DisplayLightCache.shouldBypass(display)) return;
		DisplayLightCache.putBlockLight(display, pos, cir.getReturnValueI());
	}

	@Inject(
			method = "getSkyLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$skyLightFromCache(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (!(entity instanceof Display display) || DisplayLightCache.shouldBypass(display)) return;

		int cached = DisplayLightCache.getSkyLight(display, pos);
		if (DisplayLightCache.isCached(cached)) {
			cir.setReturnValue(cached);
		}
	}

	@Inject(
			method = "getSkyLightLevel(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"))
	private void dro$storeSkyLight(Entity entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (!(entity instanceof Display display) || DisplayLightCache.shouldBypass(display)) return;
		DisplayLightCache.putSkyLight(display, pos, cir.getReturnValueI());
	}
}
*///?}
