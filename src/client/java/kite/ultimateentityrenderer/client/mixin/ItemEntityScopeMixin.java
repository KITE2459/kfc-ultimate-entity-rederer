package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.4 {
/*import kite.ultimateentityrenderer.client.instancing.EntityItemScope;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Opens EntityItemScope around this renderer's render, so ItemRendererLegacyMixin knows whose item it is.
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityScopeMixin {
	private static final String DRO_RENDER = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Inject(method = DRO_RENDER, at = @At("HEAD"), require = 0)
	private void dro$enter(CallbackInfo ci) {
		EntityItemScope.enter();
	}

	@Inject(method = DRO_RENDER, at = @At("RETURN"), require = 0)
	private void dro$exit(CallbackInfo ci) {
		EntityItemScope.exit();
	}
}
*///?}
//? if >=1.21 && <1.21.2 {
/*import kite.ultimateentityrenderer.client.instancing.EntityItemScope;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Opens EntityItemScope around this renderer's render, so ItemRendererLegacyMixin knows whose item it is.
@Mixin(ItemEntityRenderer.class)
public abstract class ItemEntityScopeMixin {
	private static final String DRO_RENDER = "render(Lnet/minecraft/world/entity/item/ItemEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

	@Inject(method = DRO_RENDER, at = @At("HEAD"), require = 0)
	private void dro$enter(CallbackInfo ci) {
		EntityItemScope.enter();
	}

	@Inject(method = DRO_RENDER, at = @At("RETURN"), require = 0)
	private void dro$exit(CallbackInfo ci) {
		EntityItemScope.exit();
	}
}
*///?}
