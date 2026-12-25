package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.9 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

// LevelExtractorStaticMixin for 1.21.2 - 1.21.8: the displays that stand still are left out of the list of
// entities to render.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererCollectMixin implements StaticDisplays.Sections {
	@Unique
	private static final String COLLECT =
			"collectVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;Ljava/util/List;)Z";

	@Shadow
	private ClientLevel level;

	@Unique
	private final BlockPos.MutableBlockPos dro$pos = new BlockPos.MutableBlockPos();

	@Inject(method = COLLECT, at = @At("HEAD"))
	private void dro$begin(Camera camera, Frustum frustum, List<Entity> output, CallbackInfoReturnable<Boolean> cir) {
		DeltaTracker delta = Minecraft.getInstance().getDeltaTracker();
		StaticDisplays.beginExtract(camera.getPosition(), frustum, this, level == null ? 0L : level.getGameTime(),
				delta.getGameTimeDeltaPartialTick(true), delta.getGameTimeDeltaTicks());
	}

	@WrapOperation(
			method = COLLECT,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;"))
	private Iterable<Entity> dro$filter(ClientLevel instance, Operation<Iterable<Entity>> original) {
		return StaticDisplays.filter(original.call(instance));
	}

	@Override
	public boolean dro$sectionVisible(int x, int y, int z) {
		if (level == null) return false;
		return level.isOutsideBuildHeight(y) || ((LevelRenderer) (Object) this).isSectionCompiled(dro$pos.set(x, y, z));
	}
}
*///?}
