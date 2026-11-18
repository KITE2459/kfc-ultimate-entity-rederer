package kite.ultimateentityrenderer.client.cache;

//? if >=1.21 && <1.21.9 {
/*import com.mojang.blaze3d.vertex.VertexConsumer;

// Swallows whatever is written to it. Handed out in place of a real buffer when the geometry that would
// have gone there is drawn as an instance instead, and the writer cannot be stopped without a redirect that
// another mod already holds (Fabric's on the item frame's model, 1.21.5 to 1.21.8).
public final class NullVertexConsumer implements VertexConsumer {
	public static final NullVertexConsumer INSTANCE = new NullVertexConsumer();

	private NullVertexConsumer() {
	}

	@Override
	public VertexConsumer addVertex(float x, float y, float z) {
		return this;
	}

	@Override
	public VertexConsumer setColor(int red, int green, int blue, int alpha) {
		return this;
	}

	@Override
	public VertexConsumer setUv(float u, float v) {
		return this;
	}

	@Override
	public VertexConsumer setUv1(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setUv2(int u, int v) {
		return this;
	}

	@Override
	public VertexConsumer setNormal(float x, float y, float z) {
		return this;
	}
}
*///?}
