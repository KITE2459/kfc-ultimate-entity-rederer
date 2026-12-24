package kite.ultimateentityrenderer.client.mixin;

//? if >=26.2 {

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import kite.ultimateentityrenderer.client.instancing.StaticDisplays;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
//? if >=26.3 {
import net.minecraft.util.Util;
//?}
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Puts {@link StaticDisplays} in front of the entity loop of vanilla's extraction. */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorStaticMixin implements StaticDisplays.Sections {
	private static final String EXTRACT = "extractVisibleEntities(Lnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/culling/Frustum;"
			+ "Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/renderer/state/level/LevelRenderState;)V";

	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	@Final
	private LevelRenderer levelRenderer;

	@Shadow
	private ClientLevel level;

	@Unique
	private final BlockPos.MutableBlockPos dro$pos = new BlockPos.MutableBlockPos();

	//? if >=26.3 {
	@Unique
	private long dro$fade;
	//?}

	@Inject(method = EXTRACT, at = @At("HEAD"))
	private void dro$begin(Camera camera, Frustum frustum, DeltaTracker deltaTracker, LevelRenderState output, CallbackInfo ci) {
		//? if >=26.3 {
		dro$fade = Util.toMillis((Double) minecraft.options.chunkSectionFadeInTime().get());
		//?}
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
		// The debug screen's entity count is the number of render states; the ones kept back are drawn all the same.
		output.lastEntityRenderStateCount += StaticDisplays.pendingCount();
	}

	@Override
	public boolean dro$sectionVisible(int x, int y, int z) {
		if (level == null) return false;
		if (level.isOutsideBuildHeight(y)) return true;
		//? if >=26.3 {
		return levelRenderer.isSectionCompiledAndVisible(dro$pos.set(x, y, z), dro$fade);
		//?} else {
		/*return levelRenderer.isSectionCompiledAndVisible(dro$pos.set(x, y, z));
		*///?}
	}
}
//?}
