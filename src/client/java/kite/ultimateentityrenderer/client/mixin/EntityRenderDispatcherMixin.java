package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.9 {

import kite.ultimateentityrenderer.client.instancing.EntityModelInstancing;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Marks the span in which an entity renderer is submitting. Entity models are only instanced inside it:
 * the same model-submit call is also made for block entities and for the first-person hand, which draw
 * with their own poses and projection and must be left to vanilla.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

	private static final String SUBMIT =
			"submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
					//? if >=26.1 {
					+ "Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;"
					//?} else {
					/*+ "Lnet/minecraft/client/renderer/state/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;"
					*///?}
					+ "Lnet/minecraft/client/renderer/SubmitNodeCollector;)V";

	@Inject(method = SUBMIT, at = @At("HEAD"))
	private void dro$enter(CallbackInfo ci) {
		EntityModelInstancing.enterEntity();
	}

	@Inject(method = SUBMIT, at = @At("RETURN"))
	private void dro$exit(CallbackInfo ci) {
		EntityModelInstancing.exitEntity();
	}
}
//?}
//? if >=1.21.2 && <1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The span in which an entity renderer draws; models are only instanced inside it, because the same
// ModelPart.render is also what block entities, the hand and menus use.
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	private static final String RENDER =
			"render(Lnet/minecraft/world/entity/Entity;DDDFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Inject(method = RENDER, at = @At("HEAD"), require = 0)
	private void dro$enter(CallbackInfo ci) {
		PartModelInstancing.enterEntity();
	}

	@Inject(method = RENDER, at = @At("RETURN"), require = 0)
	private void dro$exit(CallbackInfo ci) {
		PartModelInstancing.exitEntity();
	}
}
*///?}
//? if >=1.21 && <1.21.2 {
/*import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The span in which an entity renderer draws; models are only instanced inside it, because the same
// ModelPart.render is also what block entities, the hand and menus use.
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
	private static final String RENDER =
			"render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Inject(method = RENDER, at = @At("HEAD"), require = 0)
	private void dro$enter(CallbackInfo ci) {
		PartModelInstancing.enterEntity();
	}

	@Inject(method = RENDER, at = @At("RETURN"), require = 0)
	private void dro$exit(CallbackInfo ci) {
		PartModelInstancing.exitEntity();
	}
}
*///?}
