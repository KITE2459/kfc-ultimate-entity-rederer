package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 {
import kite.ultimateentityrenderer.client.DroProfiler;
import kite.ultimateentityrenderer.client.cull.DisplayCulling;
import kite.ultimateentityrenderer.client.light.DisplayLightCache;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Two independent fixes on the shared display renderer:
 *
 * <ol>
 *   <li>Frustum culling for displays with no explicit width/height (see {@code DisplayCulling}).</li>
 *   <li>A per-tick memo in front of the world light lookups.</li>
 * </ol>
 *
 * <p>From 1.21.2. Before that the display renderer has none of these methods and the hooks live in
 * {@code EntityRendererCullMixin} instead; this file is then empty.
 */
@Mixin(DisplayRenderer.class)
public abstract class DisplayEntityRendererMixin {

	// ------------------------------------------------------------------ frustum culling

	@Inject(
			method = "affectedByCulling(Lnet/minecraft/world/entity/Display;)Z",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$allowFrustumCulling(Display entity, CallbackInfoReturnable<Boolean> cir) {
		long start = DroProfiler.begin();
		if (DisplayCulling.shouldOverride(entity)) {
			cir.setReturnValue(true);
		}
		DroProfiler.end(DroProfiler.Section.CULLING, start);
	}

	// 26.3 added the partial tick to this method.
	//? if >=26.3 {
	@Inject(
			method = "getBoundingBoxForCulling(Lnet/minecraft/world/entity/Display;F)Lnet/minecraft/world/phys/AABB;",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$provideBoundingBox(Display entity, float partialTicks, CallbackInfoReturnable<AABB> cir) {
	//?} else {
	/*@Inject(
			method = "getBoundingBoxForCulling(Lnet/minecraft/world/entity/Display;)Lnet/minecraft/world/phys/AABB;",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$provideBoundingBox(Display entity, CallbackInfoReturnable<AABB> cir) {
	*///?}
		long start = DroProfiler.begin();
		if (DisplayCulling.shouldOverride(entity)) {
			cir.setReturnValue(DisplayCulling.computeBox(entity));
		}
		DroProfiler.end(DroProfiler.Section.CULLING, start);
	}

	// ------------------------------------------------------------------ light memo

	@Inject(
			method = "getBlockLightLevel(Lnet/minecraft/world/entity/Display;Lnet/minecraft/core/BlockPos;)I",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$blockLightFromCache(Display entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (DisplayLightCache.shouldBypass(entity)) return;

		int cached = DisplayLightCache.getBlockLight(entity, pos);
		if (DisplayLightCache.isCached(cached)) {
			cir.setReturnValue(cached);
		}
	}

	@Inject(
			method = "getBlockLightLevel(Lnet/minecraft/world/entity/Display;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"))
	private void dro$storeBlockLight(Display entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (DisplayLightCache.shouldBypass(entity)) return;
		DisplayLightCache.putBlockLight(entity, pos, cir.getReturnValueI());
	}

	@Inject(
			method = "getSkyLightLevel(Lnet/minecraft/world/entity/Display;Lnet/minecraft/core/BlockPos;)I",
			at = @At("HEAD"),
			cancellable = true)
	private void dro$skyLightFromCache(Display entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (DisplayLightCache.shouldBypass(entity)) return;

		int cached = DisplayLightCache.getSkyLight(entity, pos);
		if (DisplayLightCache.isCached(cached)) {
			cir.setReturnValue(cached);
		}
	}

	@Inject(
			method = "getSkyLightLevel(Lnet/minecraft/world/entity/Display;Lnet/minecraft/core/BlockPos;)I",
			at = @At("RETURN"))
	private void dro$storeSkyLight(Display entity, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
		if (DisplayLightCache.shouldBypass(entity)) return;
		DisplayLightCache.putSkyLight(entity, pos, cir.getReturnValueI());
	}
}
//?}
