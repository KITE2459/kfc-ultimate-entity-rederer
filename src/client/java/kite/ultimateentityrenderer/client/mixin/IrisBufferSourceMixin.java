package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import kite.ultimateentityrenderer.client.instancing.PartModelInstancing;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Iris (always, shader pack or not) replaces the level's buffer source with a subclass whose getBuffer overrides the one
// BufferSourceTypeMixin hooks; without this every entity model drawn there went to vanilla (found in-game).
// The method belongs to that mod's class, so its name is not remapped. MixinSelect leaves this mixin out
// when the mod is not loaded.
@Pseudo
@Mixin(targets = "net.irisshaders.batchedentityrendering.impl.FullyBufferedMultiBufferSource", remap = false)
public abstract class IrisBufferSourceMixin {
	@Inject(method = "getBuffer", at = @At("RETURN"), require = 0)
	private void dro$remember(RenderType type, CallbackInfoReturnable<VertexConsumer> cir) {
		PartModelInstancing.remember(cir.getReturnValue(), type);
	}
}
*///?}
