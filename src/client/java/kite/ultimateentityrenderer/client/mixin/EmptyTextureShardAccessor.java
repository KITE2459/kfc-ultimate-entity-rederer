package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.11 {
//?} else if >=1.21 {
/*import java.util.Optional;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderStateShard.EmptyTextureStateShard.class)
public interface EmptyTextureShardAccessor {
	// Protected in vanilla; a texture shard answers with its texture, others with nothing.
	@Invoker("cutoutTexture")
	Optional<ResourceLocation> dro$texture();
}
*///?}
