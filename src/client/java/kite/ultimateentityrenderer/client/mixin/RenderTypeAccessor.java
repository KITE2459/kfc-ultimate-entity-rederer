package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.11 {

import net.minecraft.client.renderer.rendertype.RenderSetup;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the texture bindings of a layer. 26.x keeps them in a package-private {@code RenderSetup}. */
@Mixin(RenderType.class)
public interface RenderTypeAccessor {
	@Accessor("state")
	RenderSetup dro$setup();

	//? if >=26.4 {
	/*@Accessor("nonOitPipeline")
	com.mojang.blaze3d.pipeline.RenderPipeline dro$pipeline();
	*///?}
}
//?} else if >=1.21.5 {
/*import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 1.21.5 to 1.21.10: a layer's textures live in its composite state, behind render state shards.
@Mixin(RenderType.CompositeRenderType.class)
public interface RenderTypeAccessor {
	@Accessor("state")
	RenderType.CompositeState dro$state();

	@Accessor("renderPipeline")
	com.mojang.blaze3d.pipeline.RenderPipeline dro$pipeline();
}
*///?} else if >=1.21 {
/*import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 1.21.4: no pipeline field; the state is all there is.
@Mixin(RenderType.CompositeRenderType.class)
public interface RenderTypeAccessor {
	@Accessor("state")
	RenderType.CompositeState dro$state();
}
*///?}
