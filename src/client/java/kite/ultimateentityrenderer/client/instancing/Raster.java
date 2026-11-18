package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.5 && <26.1 {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DepthTestFunction;
*///?}
//? if >=1.21 && <26.1 {
/*import java.util.Optional;

// 1.21.9-1.21.11 describe a pipeline's raster state as separate getters (blend, depth test, write masks,
// depth bias) where 26.1 and later have ColorTargetState and DepthStencilState. These two records carry
// the same information under the same names, so the instancing code that reads and re-applies a layer's
// state is written once.
public final class Raster {
	private Raster() {
	}

	public enum CompareOp {
		ALWAYS_PASS,
		TESTED
	}

	public record ColorTargetState(Optional<BlendFunction> blendFunction, boolean writeColor, boolean writeAlpha) {
		public static final ColorTargetState DEFAULT = new ColorTargetState(Optional.empty(), true, true);
	}

	public record DepthStencilState(DepthTestFunction function, boolean writeDepth, float biasScale, float biasConstant) {
		public CompareOp depthTest() {
			return function == DepthTestFunction.NO_DEPTH_TEST ? CompareOp.ALWAYS_PASS : CompareOp.TESTED;
		}
	}
}
*///?}
