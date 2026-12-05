package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import kite.ultimateentityrenderer.client.DroConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.DisplayRenderer;
import net.minecraft.client.renderer.entity.state.BlockDisplayEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Vanilla resolves the block model of every block display again on every frame (with Sodium or another
 * Fabric renderer that includes building its mesh), though the answer depends only on the block state: a
 * display has no world position to read. One resolved model per state is shared between all displays.
 */
@Mixin(DisplayRenderer.BlockDisplayRenderer.class)
public abstract class BlockDisplayModelCacheMixin {

	@Unique
	private static final Map<BlockState, BlockModelRenderState> dro$models = new IdentityHashMap<>();
	@Unique
	private static Object dro$modelSet;
	@Unique
	private static long dro$second;

	@WrapOperation(
			method = "extractRenderState(Lnet/minecraft/world/entity/Display$BlockDisplay;Lnet/minecraft/client/renderer/entity/state/BlockDisplayEntityRenderState;F)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockModelResolver;update(Lnet/minecraft/client/renderer/block/BlockModelRenderState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/renderer/block/model/BlockDisplayContext;)V"))
	private void dro$sharedModel(
			BlockModelResolver resolver,
			BlockModelRenderState own,
			BlockState blockState,
			BlockDisplayContext context,
			Operation<Void> resolve,
			@Local(argsOnly = true) BlockDisplayEntityRenderState state) {
		DroConfig config = DroConfig.get();
		if (!config.enabled || !config.cacheBlockModels) {
			resolve.call(resolver, own, blockState, context);
			return;
		}
		Minecraft client = Minecraft.getInstance();
		// A resource reload makes a new model set. The clock covers a model that changes with the date or a
		// mod's setting: it is at most a second late.
		Object modelSet = client.getModelManager().getBlockModelSet();
		long second = System.nanoTime() / 1_000_000_000L;
		if (modelSet != dro$modelSet || second != dro$second) {
			dro$models.clear();
			dro$modelSet = modelSet;
			dro$second = second;
		}
		BlockModelRenderState shared = dro$models.get(blockState);
		if (shared == null) {
			// Never resolved into the caller's object: nothing but this map may hold a shared one.
			shared = new BlockModelRenderState();
			resolve.call(resolver, shared, blockState, context);
			dro$models.put(blockState, shared);
		}
		((BlockDisplayStateAccessor) state).dro$setBlockModel(shared);
	}
}
//?}
