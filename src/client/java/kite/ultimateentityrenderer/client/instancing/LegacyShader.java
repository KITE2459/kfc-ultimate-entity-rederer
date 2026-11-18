package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.2 && <1.21.5 {
/*import java.util.Map;
import java.util.Set;
import kite.ultimateentityrenderer.client.mixin.ShaderShardAccessor;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.ShaderProgram;

// The shader a layer draws with: its path under assets/minecraft/shaders and the defines it was made with.
record LegacyShader(String path, Map<String, String> values, Set<String> flags) {
	static LegacyShader of(RenderStateShard.ShaderStateShard shard) {
		ShaderProgram program = ((ShaderShardAccessor) (Object) shard).dro$shader().orElseThrow();
		return new LegacyShader(program.configId().getPath(), program.defines().values(), program.defines().flags());
	}
}
*///?} else if >=1.21 && <1.21.2 {
/*import java.util.Map;
import java.util.Set;
import kite.ultimateentityrenderer.client.mixin.ShaderShardAccessor;
import net.minecraft.client.renderer.RenderStateShard;

record LegacyShader(String path, Map<String, String> values, Set<String> flags) {
	static LegacyShader of(RenderStateShard.ShaderStateShard shard) {
		String name = ((ShaderShardAccessor) (Object) shard).dro$shader().orElseThrow().get().getName();
		return new LegacyShader("core/" + name, Map.of(), Set.of());
	}
}
*///?}
