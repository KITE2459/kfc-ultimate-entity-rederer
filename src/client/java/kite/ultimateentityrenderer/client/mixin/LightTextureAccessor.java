package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.5 {
/*import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LightTexture.class)
public interface LightTextureAccessor {
	@Accessor("target")
	TextureTarget dro$target();
}
*///?} else if >=1.21 && <1.21.2 {
/*import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LightTexture.class)
public interface LightTextureAccessor {
	@Accessor("lightTexture")
	DynamicTexture dro$texture();
}
*///?}
