package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21 {

//? if >=26.3 {
import com.mojang.renderpearl.api.GpuFormat;
//? if >=26.4 {
/*import com.mojang.blaze3d.vertex.VertexFormat;
*///?} else {
import com.mojang.renderpearl.api.vertex.VertexFormat;
//?}
//?} else if >=26.2 {
/*import com.mojang.blaze3d.GpuFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
*///?} else if >=1.21.6 {
/*import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
*///?}

/**
 * The two vertex streams of an instanced draw, declared to the render pass API so the same code
 * serves the OpenGL and Vulkan backends. Names must match the inputs of {@code display_instanced.vsh};
 * the locations come from the shader.
 *
 * <ul>
 *   <li>binding 0, step rate 0: the mesh itself, uploaded once;</li>
 *   <li>binding 1, step rate 1: one record per display, rewritten every frame.</li>
 * </ul>
 */
public final class DisplayVertexFormat {
	private DisplayVertexFormat() {
	}

	/** position(12) + colour(4) + uv(8) + captured light(4) + normal(3 + 1 pad). */
	public static final int VERTEX_STRIDE = 32;

	/** mat4(64) + mat3(36) + light/overlay(8) + tint(4). */
	public static final int INSTANCE_STRIDE = 112;

	//? if >=26.2 {
	public static final VertexFormat VERTEX = VertexFormat.builder(0)
			.addAttribute("Position", GpuFormat.RGB32_FLOAT)
			.addAttribute("Color", GpuFormat.RGBA8_UNORM)
			.addAttribute("UV0", GpuFormat.RG32_FLOAT)
			// Zero means "use the instance light"; anything else is an emissive material's own value.
			.addAttribute("CapturedUV2", GpuFormat.RG16_SINT)
			.addAttribute("Normal", GpuFormat.RGBA8_SNORM)
			.build();

	// Matrices are declared column by column under distinct names; a plain vec4/vec3 input per
	// column is the least a shader compiler can get wrong.
	public static final VertexFormat INSTANCE = VertexFormat.builder(1)
			.addAttribute("M0", GpuFormat.RGBA32_FLOAT)
			.addAttribute("M1", GpuFormat.RGBA32_FLOAT)
			.addAttribute("M2", GpuFormat.RGBA32_FLOAT)
			.addAttribute("M3", GpuFormat.RGBA32_FLOAT)
			.addAttribute("N0", GpuFormat.RGB32_FLOAT)
			.addAttribute("N1", GpuFormat.RGB32_FLOAT)
			.addAttribute("N2", GpuFormat.RGB32_FLOAT)
			// xy = lightmap uv, zw = overlay uv
			.addAttribute("LightOverlay", GpuFormat.RGBA16_SINT)
			.addAttribute("Tint", GpuFormat.RGBA8_UNORM)
			.build();
	//?} else if >=1.21.6 {
	/*// 26.1 has no per-instance stream (VertexFormat.builder() takes no step rate), so only the mesh is a
	// vertex format; the instance records travel in a uniform block (see RenderCompat). The elements are
	// vanilla's own, in the order of the locations in the vertex shader: the layout is the same 32 bytes.
	public static final VertexFormat VERTEX = VertexFormat.builder()
			.add("Position", VertexFormatElement.POSITION)
			.add("Color", VertexFormatElement.COLOR)
			.add("UV0", VertexFormatElement.UV0)
			// Zero means "use the instance light"; anything else is an emissive material's own value.
			.add("CapturedUV2", VertexFormatElement.UV2)
			.add("Normal", VertexFormatElement.NORMAL)
			.padding(1)
			.build();
	*///?}
}
//?}
