package kite.ultimateentityrenderer.client.mixin;

//? if <1.21.9 {
/*import kite.ultimateentityrenderer.client.instancing.DeferredNameTags;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// See DeferredNameTags: drawn after the instances, so a tag's backdrop lies over them.
@Mixin(EntityRenderer.class)
public abstract class EntityRendererNameTagMixin {
	@ModifyVariable(method = "renderNameTag", at = @At("HEAD"), argsOnly = true, require = 0)
	private MultiBufferSource dro$deferNameTag(MultiBufferSource buffers) {
		return DeferredNameTags.route(buffers);
	}
}
*///?}
