package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 && <1.21.5 {
/*import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import kite.ultimateentityrenderer.client.mixin.BooleanShardAccessor;
import kite.ultimateentityrenderer.client.mixin.CompositeStateLegacyAccessor;
import kite.ultimateentityrenderer.client.mixin.DepthTestShardAccessor;
import kite.ultimateentityrenderer.client.mixin.RenderTypeAccessor;
import kite.ultimateentityrenderer.client.mixin.WriteMaskShardAccessor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

// A 1.21.4 render type read the way a 1.21.5 pipeline is: shader, defines, cull, blend, depth. Built from
// the render state shards, which hold the same information as setup code. A layer that has any state this
// does not reproduce (texture matrix, view offset layering, an unknown blend) throws, and the caller then
// leaves it to the vanilla renderer.
public final class RenderPipeline {
	// What a 1.21.5 pipeline's ShaderDefines answers: the values and the bare flags.
	public record Defines(java.util.Map<String, String> values, Set<String> flags) {
	}

	private final ResourceLocation shader;
	private final Defines defines;
	private final boolean cull;
	private final Optional<BlendFunction> blend;
	private final boolean writeColor;
	private final boolean writeDepth;
	private final DepthTestFunction depthFunction;
	private final float biasScale;
	private final float biasConstant;

	private RenderPipeline(ResourceLocation shader, Defines defines, boolean cull, Optional<BlendFunction> blend,
			boolean writeColor, boolean writeDepth, DepthTestFunction depthFunction, float biasScale, float biasConstant) {
		this.shader = shader;
		this.defines = defines;
		this.cull = cull;
		this.blend = blend;
		this.writeColor = writeColor;
		this.writeDepth = writeDepth;
		this.depthFunction = depthFunction;
		this.biasScale = biasScale;
		this.biasConstant = biasConstant;
	}

	public static RenderPipeline of(RenderType layer) {
		CompositeStateLegacyAccessor state = (CompositeStateLegacyAccessor) (Object) ((RenderTypeAccessor) (Object) layer).dro$state();

		LegacyShader program = LegacyShader.of(state.dro$shaderState());
		String path = program.path();
		ResourceLocation id = ResourceLocation.withDefaultNamespace(path);

		// The two glint layers that are reproduced scroll their texture; RenderLayerInfo takes the matrix from them.
		boolean glint = layer == RenderCompat.glintPass() || layer == RenderCompat.armorGlintPass();
		if (!glint && !"default_texturing".equals(state.dro$texturingState().toString())) {
			throw new IllegalStateException("texturing state " + state.dro$texturingState());
		}
		float biasScale = 0.0F;
		float biasConstant = 0.0F;
		String layering = state.dro$layeringState().toString();
		if (layering.equals("polygon_offset_layering")) {
			biasScale = -1.0F;
			biasConstant = -10.0F;
		} else if (layering.equals("view_offset_z_layering") || layering.equals("view_offset_z_layering_forward")) {
			// Vanilla scales the model-view matrix by 1 -/+ 1/4096 for these. An infinite bias scale marks it,
			// and the constant carries the factor; GlBackend sends it to the shader instead of a polygon offset.
			biasScale = Float.POSITIVE_INFINITY;
			biasConstant = layering.endsWith("forward") ? 1.0F + 1.0F / 4096.0F : 1.0F - 1.0F / 4096.0F;
		} else if (!layering.equals("no_layering")) {
			throw new IllegalStateException("layering state " + layering);
		}

		Optional<BlendFunction> blend = switch (state.dro$transparencyState().toString()) {
			case "no_transparency" -> Optional.empty();
			case "glint_transparency" -> Optional.of(BlendFunction.GLINT);
			case "translucent_transparency" -> Optional.of(BlendFunction.TRANSLUCENT);
			case "additive_transparency", "lightning_transparency" -> Optional.of(BlendFunction.ADDITIVE);
			default -> throw new IllegalStateException("transparency " + state.dro$transparencyState());
		};

		String fn = ((DepthTestShardAccessor) (Object) state.dro$depthTestState()).dro$functionName();
		DepthTestFunction depth = switch (fn) {
			case "<=" -> DepthTestFunction.LEQUAL_DEPTH_TEST;
			case "==" -> DepthTestFunction.EQUAL_DEPTH_TEST;
			case "<" -> DepthTestFunction.LESS_DEPTH_TEST;
			case ">" -> DepthTestFunction.GREATER_DEPTH_TEST;
			case "always" -> DepthTestFunction.NO_DEPTH_TEST;
			default -> throw new IllegalStateException("depth function " + fn);
		};

		WriteMaskShardAccessor mask = (WriteMaskShardAccessor) (Object) state.dro$writeMaskState();
		boolean cull = ((BooleanShardAccessor) (Object) state.dro$cullState()).dro$enabled();

		Set<String> flags = new HashSet<>(program.flags());
		if (path.contains("eyes") || path.contains("emissive") || !((BooleanShardAccessor) (Object) state.dro$lightmapState()).dro$enabled()) {
			flags.add("EMISSIVE");
		}
		if (path.contains("armor") || !((BooleanShardAccessor) (Object) state.dro$overlayState()).dro$enabled()) {
			flags.add("NO_OVERLAY");
		}
		Defines defines = new Defines(program.values(), flags);

		return new RenderPipeline(id, defines, cull, blend, mask.dro$writeColor(), mask.dro$writeDepth(), depth, biasScale, biasConstant);
	}

	public ResourceLocation getVertexShader() {
		return shader;
	}

	public ResourceLocation getFragmentShader() {
		return shader;
	}

	public Defines getShaderDefines() {
		return defines;
	}

	public boolean isCull() {
		return cull;
	}

	public Optional<BlendFunction> getBlendFunction() {
		return blend;
	}

	public boolean isWriteColor() {
		return writeColor;
	}

	public boolean isWriteAlpha() {
		return writeColor;
	}

	public boolean isWriteDepth() {
		return writeDepth;
	}

	public DepthTestFunction getDepthTestFunction() {
		return depthFunction;
	}

	public float getDepthBiasScaleFactor() {
		return biasScale;
	}

	public float getDepthBiasConstant() {
		return biasConstant;
	}
}
*///?}
