package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderType;
*///?}

/** Stand-in for the old {@code MultiBufferSource}, which 26.x no longer has: one consumer per layer. */
public interface LayerBuffers {
	VertexConsumer getBuffer(RenderType layer);

	/**
	 * A separate buffer for the text background quad. It shares its {@code RenderType} with underline
	 * and strikethrough quads, but is tinted by a different colour, so it has to stay its own layer.
	 */
	VertexConsumer getBackgroundBuffer(RenderType layer);

	/**
	 * Keeps only the quads whose vertices carry exactly this light value, and resets their light to the
	 * capture value. Lets one render call that lit its parts with distinct marker values (a painting,
	 * lit per block) be split into one mesh per part. Applies when the capture is baked.
	 */
	default void keepOnlyLight(int marker) {
	}
}
//?}
