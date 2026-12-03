package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import java.util.LinkedHashMap;

// Name tags, held back until the instances are drawn. Up to 1.21.8 entities draw as they are visited, ours only
// after the last one, and a tag's see-through backdrop writes no depth: our geometry would paint over it.
public final class DeferredNameTags {
	private static MultiBufferSource.BufferSource source;
	private static boolean pending;

	private DeferredNameTags() {
	}

	// The buffers a name tag is to be written into: ours while a frame is collecting instances.
	public static MultiBufferSource route(MultiBufferSource vanilla) {
		if (!DisplayInstancing.isActive() || !DisplayInstancing.manager().isCollecting()) return vanilla;
		// A subclass is a batching mod's (Iris, ImmediatelyFast): it holds text back past our draw itself.
		if (vanilla instanceof MultiBufferSource.BufferSource && vanilla.getClass() != MultiBufferSource.BufferSource.class) return vanilla;
		if (source == null) {
			// A buffer of its own for every render type: a shared one would be flushed at each change of type.
			source = MultiBufferSource.immediateWithBuffers(new LinkedHashMap<RenderType, ByteBufferBuilder>() {
				@Override
				public ByteBufferBuilder get(Object type) {
					return computeIfAbsent((RenderType) type, t -> new ByteBufferBuilder(1536));
				}
			}, new ByteBufferBuilder(1536));
		}
		pending = true;
		return source;
	}

	public static void flush() {
		if (!pending) return;
		pending = false;
		source.endBatch();
	}
}
*///?}
