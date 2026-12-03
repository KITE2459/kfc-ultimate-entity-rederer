package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.11 {

import java.util.Map;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
	/** Keyed by sampler name; the value is a package-private record read through {@link TextureBindingAccessor}. */
	@Accessor("textures")
	Map<String, Object> dro$textures();

	@Accessor("textureTransform")
	net.minecraft.client.renderer.rendertype.TextureTransform dro$textureTransform();

	@Accessor("useLightmap")
	boolean dro$useLightmap();

	@Accessor("useOverlay")
	boolean dro$useOverlay();
}
//?}
