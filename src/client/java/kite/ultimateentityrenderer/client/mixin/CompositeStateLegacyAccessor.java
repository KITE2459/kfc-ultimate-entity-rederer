package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.5 {
/*import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderType.CompositeState.class)
public interface CompositeStateLegacyAccessor {
	@Accessor("shaderState")
	RenderStateShard.ShaderStateShard dro$shaderState();

	@Accessor("transparencyState")
	RenderStateShard.TransparencyStateShard dro$transparencyState();

	@Accessor("depthTestState")
	RenderStateShard.DepthTestStateShard dro$depthTestState();

	@Accessor("cullState")
	RenderStateShard.CullStateShard dro$cullState();

	@Accessor("lightmapState")
	RenderStateShard.LightmapStateShard dro$lightmapState();

	@Accessor("overlayState")
	RenderStateShard.OverlayStateShard dro$overlayState();

	@Accessor("layeringState")
	RenderStateShard.LayeringStateShard dro$layeringState();

	@Accessor("texturingState")
	RenderStateShard.TexturingStateShard dro$texturingState();

	@Accessor("writeMaskState")
	RenderStateShard.WriteMaskStateShard dro$writeMaskState();
}
*///?}
