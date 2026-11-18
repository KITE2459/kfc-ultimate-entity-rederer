package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Remembers which layer each buffer was handed out for: a model part is drawn into a bare buffer, and this is
// the only place its render type is known.
@Mixin(MultiBufferSource.BufferSource.class)
public abstract class BufferSourceTypeMixin {
	@Inject(method = "getBuffer(Lnet/minecraft/client/renderer/RenderType;)Lcom/mojang/blaze3d/vertex/VertexConsumer;", at = @At("RETURN"), require = 0)
	private void dro$remember(RenderType type, CallbackInfoReturnable<VertexConsumer> cir) {
		PartModelInstancing.remember(cir.getReturnValue(), type);
	}
}
*///?}
