package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Armour with its glint is drawn into one buffer that writes to both: this is where the two can be told apart.
@Mixin(VertexMultiConsumer.class)
public abstract class VertexMultiConsumerMixin {
	@Inject(
			method = "create(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/VertexConsumer;)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
			at = @At("RETURN"), require = 0)
	private static void dro$pair(VertexConsumer first, VertexConsumer second, CallbackInfoReturnable<VertexConsumer> cir) {
		PartModelInstancing.rememberPair(cir.getReturnValue(), first, second);
	}
}
*///?}
