package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 && <1.21.5 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSystem.class)
public interface RenderSystemAccessor {
	@Accessor("shaderLightDirections")
	static Vector3f[] dro$lights() {
		throw new AssertionError();
	}
}
*///?}
