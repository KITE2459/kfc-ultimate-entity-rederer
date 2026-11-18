package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// The root call of a model tree: instanced when PartModelInstancing can, otherwise drawn by vanilla with its
// own recursion marked so the calls on the children are left alone.
@Mixin(ModelPart.class)
public abstract class ModelPartRenderMixin {
	@Inject(
			method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
			at = @At("HEAD"),
			cancellable = true,
			require = 0)
	private void dro$instance(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
		if (PartModelInstancing.tryInstance((ModelPart) (Object) this, poseStack, buffer, light, overlay, color)) {
			ci.cancel();
			return;
		}
		PartModelInstancing.enterVanilla();
	}

	@Inject(
			method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
			at = @At("RETURN"), require = 0)
	private void dro$leave(PoseStack poseStack, VertexConsumer buffer, int light, int overlay, int color, CallbackInfo ci) {
		PartModelInstancing.exitVanilla();
	}
}
*///?}
