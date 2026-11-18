package kite.ultimateentityrenderer.client.mixin;

//? if >=1.21 {

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Reaches the two private things a model part's instancing needs: its children, and its own cubes. */
@Mixin(ModelPart.class)
public interface ModelPartAccessor {
	@Accessor("children")
	Map<String, ModelPart> dro$children();

	/** Compiles this part's own cubes (not its children) into a buffer under the given pose. */
	@Invoker("compile")
	void dro$compile(PoseStack.Pose pose, VertexConsumer builder, int lightCoords, int overlayCoords, int color);
}
//?}
