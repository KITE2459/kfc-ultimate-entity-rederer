package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

// 1.21.5 to 1.21.8 draw a display straight into a MultiBufferSource, so the capture is a buffer source
// that records instead: every layer the renderer asks for becomes a recorded layer. The text
// background is the one layer that has to be told apart, because it is tinted on its own.
public final class CapturingBufferSource implements MultiBufferSource {
	// Why the last capture was refused; nothing is ever refused here, but the cache reads it.
	public static String lastRefusal = "";

	private final LayerBuffers buffers;

	public CapturingBufferSource(LayerBuffers buffers) {
		this.buffers = buffers;
	}

	@Override
	public VertexConsumer getBuffer(RenderType layer) {
		if (layer == RenderType.textBackground() || layer == RenderType.textBackgroundSeeThrough()) {
			return buffers.getBackgroundBuffer(layer);
		}
		return buffers.getBuffer(layer);
	}
}
*///?}
