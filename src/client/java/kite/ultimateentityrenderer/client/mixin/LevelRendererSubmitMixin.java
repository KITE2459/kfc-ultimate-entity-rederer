package kite.ultimateentityrenderer.client.mixin;

//? if <26.1 && >=1.21.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.compat.SectionVisibility;
import kite.ultimateentityrenderer.client.instancing.DisplayInstancing;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.11 has no end-of-extraction event either. The level renderer submits its entities in one method,
// so collection starts at its head: after last frame's draw, before the first display is submitted.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererSubmitMixin implements StaticDisplays.Sections {
	@Unique
	private static final String EXTRACT = "extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;"
			+ "Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/LevelRenderState;)V";

	@Shadow
	private ClientLevel level;

	@Unique
	private final BlockPos.MutableBlockPos dro$pos = new BlockPos.MutableBlockPos();

	// Displays that stand still: see StaticDisplays and LevelExtractorStaticMixin.
	@Inject(method = EXTRACT, at = @At("HEAD"))
	private void dro$beginExtract(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
		StaticDisplays.beginExtract(camera.position(), frustum, this, level == null ? 0L : level.getGameTime(),
				deltaTracker.getGameTimeDeltaPartialTick(true), deltaTracker.getGameTimeDeltaTicks());
	}

	@WrapOperation(
			method = EXTRACT,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;"))
	private Iterable<Entity> dro$filter(ClientLevel instance, Operation<Iterable<Entity>> original) {
		return StaticDisplays.filter(original.call(instance));
	}

	@Override
	public boolean dro$sectionVisible(int x, int y, int z) {
		if (level == null) return false;
		return level.isOutsideBuildHeight(y) || SectionVisibility.visible((LevelRenderer) (Object) this, dro$pos.set(x, y, z));
	}

	@Inject(
			method = "submitEntities(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/state/LevelRenderState;"
					+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
			at = @At("HEAD"))
	private void dro$beginFrame(CallbackInfo ci) {
		DisplayInstancing.beginFrame();
	}
}
*///?}
