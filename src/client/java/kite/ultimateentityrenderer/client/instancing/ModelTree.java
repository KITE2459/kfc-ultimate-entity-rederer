package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Collection;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;

/**
 * A model's part tree copied into arrays once, so walking it every frame allocates nothing (iterating
 * a part's child map made an iterator per part per entity per frame).
 *
 * <p>The walk is {@code ModelPart#render} with "write this part's vertices" replaced by a call to the
 * sink: an invisible part and everything under it is skipped, a part with nothing of its own and no
 * children is skipped, and a part marked skip-draw is passed over but still moves its children. A
 * part's children never change after the model is baked, so the copy cannot go stale; the pose and the
 * flags are read from the live part every time.
 */
public final class ModelTree {
	private ModelTree() {
	}

	public static final class Node {
		final ModelPart part;
		/** What to hand the sink for this part, or null when the part has nothing of its own to draw. */
		final Object payload;
		final Node[] children;

		Node(ModelPart part, Object payload, Node[] children) {
			this.part = part;
			this.payload = payload;
			this.children = children;
		}
	}

	@FunctionalInterface
	public interface Sink {
		void accept(Object payload, PoseStack.Pose pose);
	}

	/**
	 * @param childrenOf a part's children, in the order the part itself iterates them
	 * @param payloadOf  the payload for a part, or null for none
	 */
	public static Node build(
			ModelPart part, Function<ModelPart, Collection<ModelPart>> childrenOf, Function<ModelPart, Object> payloadOf) {
		Collection<ModelPart> children = childrenOf.apply(part);
		Node[] nodes = new Node[children.size()];
		int i = 0;
		for (ModelPart child : children) nodes[i++] = build(child, childrenOf, payloadOf);
		return new Node(part, payloadOf.apply(part), nodes);
	}

	public static void walk(Node node, PoseStack stack, Sink sink) {
		ModelPart part = node.part;
		if (!part.visible) return;
		if (node.payload == null && node.children.length == 0) return;

		stack.pushPose();
		part.translateAndRotate(stack);
		if (node.payload != null && !part.skipDraw) sink.accept(node.payload, stack.last());
		for (Node child : node.children) walk(child, stack, sink);
		stack.popPose();
	}
}
//?}
