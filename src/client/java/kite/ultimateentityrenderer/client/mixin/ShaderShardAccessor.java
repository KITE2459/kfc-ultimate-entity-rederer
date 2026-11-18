package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21.2 && <1.21.5 {
/*import java.util.Optional;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.ShaderProgram;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderStateShard.ShaderStateShard.class)
public interface ShaderShardAccessor {
	@Accessor("shader")
	Optional<ShaderProgram> dro$shader();
}
*///?} else if >=1.21 && <1.21.2 {
/*import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 1.21 and 1.21.1 name a shader by the instance a supplier makes; there are no shader programs or defines yet.
@Mixin(RenderStateShard.ShaderStateShard.class)
public interface ShaderShardAccessor {
	@Accessor("shader")
	Optional<Supplier<ShaderInstance>> dro$shader();
}
*///?}
