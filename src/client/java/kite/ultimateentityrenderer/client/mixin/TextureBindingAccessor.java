package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.11 {

//? if >=26.3 {
import com.mojang.renderpearl.api.textures.GpuSampler;
//?} else {
/*import com.mojang.blaze3d.textures.GpuSampler;
*///?}
import java.util.function.Supplier;
//? if >=1.21.11 {
import net.minecraft.resources.Identifier;
//?} else {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** {@code RenderSetup.TextureBinding} is a package-private record, so its components go through here. */
@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
public interface TextureBindingAccessor {
	@Accessor("location")
	//? if >=1.21.11 {
	Identifier dro$location();
	//?} else {
	/*ResourceLocation dro$location();
	*///?}

	@Accessor("sampler")
	Supplier<GpuSampler> dro$sampler();
}
//?}
