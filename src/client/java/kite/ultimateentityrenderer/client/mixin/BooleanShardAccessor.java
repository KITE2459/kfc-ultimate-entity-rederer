package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.5 {
/*import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// The cull, lightmap and overlay shards all keep their switch in this package-private base class.
@Mixin(targets = "net.minecraft.client.renderer.RenderStateShard$BooleanStateShard")
public interface BooleanShardAccessor {
	@Accessor("enabled")
	boolean dro$enabled();
}
*///?}
