package kite.ultimateentityrenderer.client.mixin;

//? if >=26.1 && <26.2 {
/*
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The same as LevelExtractorStaticMixin for 26.1, where the extraction still lives in the level renderer.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererStaticMixin implements StaticDisplays.Sections {
	private static final String EXTRACT = "extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;"
			+ "Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V";

	@Shadow
	private ClientLevel level;

	@Shadow
	public abstract boolean isSectionCompiledAndVisible(BlockPos pos);

	@Unique
	private final BlockPos.MutableBlockPos dro$pos = new BlockPos.MutableBlockPos();

	@Inject(method = EXTRACT, at = @At("HEAD"))
	private void dro$begin(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
		StaticDisplays.beginExtract(camera.position(), frustum, this, level == null ? 0L : level.getGameTime(),
				deltaTracker.getGameTimeDeltaPartialTick(true), deltaTracker.getGameTimeDeltaTicks());
	}

	@WrapOperation(
			method = EXTRACT,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;"))
	private Iterable<Entity> dro$filter(ClientLevel instance, Operation<Iterable<Entity>> original) {
		return StaticDisplays.filter(original.call(instance));
	}

	@Inject(method = EXTRACT, at = @At("RETURN"))
	private void dro$count(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
		output.lastEntityRenderStateCount += StaticDisplays.pendingCount();
	}

	@Override
	public boolean dro$sectionVisible(int x, int y, int z) {
		if (level == null) return false;
		return level.isOutsideBuildHeight(y) || isSectionCompiledAndVisible(dro$pos.set(x, y, z));
	}
}
*///?}
