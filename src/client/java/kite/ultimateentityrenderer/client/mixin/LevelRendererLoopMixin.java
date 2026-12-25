package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// LevelExtractorStaticMixin for 1.21 and 1.21.1: the displays that stand still are left out of the loop that
// renders the entities. LevelRendererImmediateMixin writes their records when that loop is done.
@Mixin(LevelRenderer.class)
public abstract class LevelRendererLoopMixin implements StaticDisplays.Sections {
	@Shadow
	private ClientLevel level;

	@Shadow
	private Frustum cullingFrustum;

	@Unique
	private final BlockPos.MutableBlockPos dro$pos = new BlockPos.MutableBlockPos();

	@WrapOperation(
			method = "renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;"
					+ "Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;entitiesForRendering()Ljava/lang/Iterable;"))
	private Iterable<Entity> dro$filter(ClientLevel instance, Operation<Iterable<Entity>> original,
			@Local(argsOnly = true) DeltaTracker delta, @Local(argsOnly = true) Camera camera) {
		StaticDisplays.beginExtract(camera.getPosition(), cullingFrustum, this, instance.getGameTime(),
				delta.getGameTimeDeltaPartialTick(true), delta.getGameTimeDeltaTicks());
		return StaticDisplays.filter(original.call(instance));
	}

	@Override
	public boolean dro$sectionVisible(int x, int y, int z) {
		if (level == null) return false;
		return level.isOutsideBuildHeight(y) || ((LevelRenderer) (Object) this).isSectionCompiled(dro$pos.set(x, y, z));
	}
}
*///?}
