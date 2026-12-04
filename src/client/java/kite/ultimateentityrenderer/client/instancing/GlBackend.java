package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.5 && <1.21.6 {
/*import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DepthTestFunction;
*///?}
//? if >=1.21 && <1.21.6 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

// The 1.21.5 draw. That version's RenderPass has no instanced draw, no per-instance vertex stream and no
// uniform blocks, so nothing it offers can express one draw for many displays; this talks to GL directly
// (a program of our own, a VAO per mesh, glDrawElementsInstanced). Everything is on the render thread.
//
// Vanilla's command encoder remembers what it last bound (program, vertex array) and skips a rebind it
// thinks is redundant, so begin() records the live GL state and end() puts every piece of it back.
public final class GlBackend {
	private static final Logger LOGGER = LoggerFactory.getLogger("kfc-ultimate-entity-renderer/gl");
	private static final ResourceLocation VERTEX_SOURCE =
			ResourceLocation.fromNamespaceAndPath("kfc-ultimate-entity-renderer", "shaders/display_instanced_gl.vsh");
	private static final ResourceLocation FRAGMENT_SOURCE =
			ResourceLocation.fromNamespaceAndPath("kfc-ultimate-entity-renderer", "shaders/display_instanced_gl.fsh");

	private GlBackend() {
	}

	private static Boolean supported;
	// The instance divisor: core from GL 3.3, or ARB_instanced_arrays on a 3.2 context.
	private static boolean arbDivisor;

	// The game asks for a 3.2 core context, and some drivers hand out exactly that: OpenGL33 is then false
	// although the divisor is there as ARB_instanced_arrays (or exported anyway). What matters is whether the
	// function pointers exist; calling one that does not kills the JVM, so this is decided before any mesh.
	public static boolean isSupported() {
		if (supported == null) {
			boolean ok;
			String version = "?";
			try {
				org.lwjgl.opengl.GLCapabilities caps = GL.getCapabilities();
				version = GL11.glGetString(GL11.GL_VERSION);
				boolean core = caps.glVertexAttribDivisor != 0L;
				arbDivisor = !core && caps.glVertexAttribDivisorARB != 0L;
				ok = (core || arbDivisor) && caps.glDrawElementsInstanced != 0L && caps.glVertexAttribIPointer != 0L;
			} catch (Throwable t) {
				ok = false;
			}
			if (ok) LOGGER.info("Instanced drawing through raw GL on {} ({} divisor)", version, arbDivisor ? "ARB" : "core");
			else LOGGER.warn("This GL context ({}) has no instanced attributes; instancing stays off.", version);
			supported = ok;
		}
		return supported;
	}

	private static void divisor(int index) {
		if (arbDivisor) org.lwjgl.opengl.ARBInstancedArrays.glVertexAttribDivisorARB(index, 1);
		else GL33.glVertexAttribDivisor(index, 1);
	}

	// The vertex inputs in location order; bound by name before linking (GLSL 150 has no layout locations).
	private static final String[] ATTRIBUTES = {
			"Position", "Color", "UV0", "CapturedUV2", "Normal",
			"M0", "M1", "M2", "M3", "N0", "N1", "N2", "LightOverlay", "Tint"};

	// ------------------------------------------------------------------ shared quad indices

	private static int quadIndexBuffer;
	private static int quadIndexCapacity;

	public static int quadIndexBuffer(int indexCount) {
		if (quadIndexBuffer == 0) quadIndexBuffer = GL15.glGenBuffers();
		if (indexCount > quadIndexCapacity) {
			int quads = Math.max((indexCount + 5) / 6, 256);
			quads = Math.max(quads, quadIndexCapacity / 6 * 2);
			ByteBuffer data = MemoryUtil.memAlloc(quads * 6 * 4);
			try {
				for (int q = 0; q < quads; q++) {
					int v = q * 4;
					data.putInt(v).putInt(v + 1).putInt(v + 2).putInt(v + 2).putInt(v + 3).putInt(v);
				}
				data.flip();
				// ARRAY_BUFFER as the upload target: a bind of ELEMENT_ARRAY_BUFFER would replace the binding of
				// whatever vertex array is current.
				GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, quadIndexBuffer);
				GlApi._glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
				GlApi._glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
			} finally {
				MemoryUtil.memFree(data);
			}
			quadIndexCapacity = quads * 6;
		}
		return quadIndexBuffer;
	}

	// ------------------------------------------------------------------ vertex layout

	// Same layout as the instanced shaders of the other versions: 32-byte vertex, 112-byte instance record.
	public static void setupVertexAttributes() {
		int stride = DisplayVertexFormat.VERTEX_STRIDE;
		GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L);
		GL20.glVertexAttribPointer(1, 4, GL11.GL_UNSIGNED_BYTE, true, stride, 12L);
		GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, stride, 16L);
		GL30.glVertexAttribIPointer(3, 2, GL11.GL_SHORT, stride, 24L);
		GL20.glVertexAttribPointer(4, 3, GL11.GL_BYTE, true, stride, 28L);
		for (int i = 0; i <= 4; i++) GL20.glEnableVertexAttribArray(i);
	}

	public static void setupInstanceAttributes() {
		int stride = DisplayVertexFormat.INSTANCE_STRIDE;
		GL20.glVertexAttribPointer(5, 4, GL11.GL_FLOAT, false, stride, 0L);
		GL20.glVertexAttribPointer(6, 4, GL11.GL_FLOAT, false, stride, 16L);
		GL20.glVertexAttribPointer(7, 4, GL11.GL_FLOAT, false, stride, 32L);
		GL20.glVertexAttribPointer(8, 4, GL11.GL_FLOAT, false, stride, 48L);
		GL20.glVertexAttribPointer(9, 3, GL11.GL_FLOAT, false, stride, 64L);
		GL20.glVertexAttribPointer(10, 3, GL11.GL_FLOAT, false, stride, 76L);
		GL20.glVertexAttribPointer(11, 3, GL11.GL_FLOAT, false, stride, 88L);
		GL30.glVertexAttribIPointer(12, 4, GL11.GL_SHORT, stride, 100L);
		GL20.glVertexAttribPointer(13, 4, GL11.GL_UNSIGNED_BYTE, true, stride, 108L);
		for (int i = 5; i <= 13; i++) {
			GL20.glEnableVertexAttribArray(i);
			divisor(i);
		}
	}

	// ------------------------------------------------------------------ programs

	private static final Map<String, Program> PROGRAMS = new HashMap<>();
	// Bumped once per draw; a program re-sends the per-frame uniforms the first time it is bound in a frame.
	private static int frame;

	private static final Matrix4f modelView = new Matrix4f();
	private static final Matrix4f projection = new Matrix4f();
	private static final Vector3f light0 = new Vector3f();
	private static final Vector3f light1 = new Vector3f();
	private static final float[] FOG = new float[7];
	private static int fogShape;
	private static float fogStart;
	private static float fogEnd;
	private static float fogRed;
	private static float fogGreen;
	private static float fogBlue;
	private static float fogAlpha;

	private static final class Program {
		final int id;
		final int modelViewMat;
		final int projMat;
		final int fogShapeLoc;
		final int fogStartLoc;
		final int fogEndLoc;
		final int fogColorLoc;
		final int light0Loc;
		final int light1Loc;
		final int viewScaleLoc;
		final int textureMatLoc;
		final int glintAlphaLoc;
		int stamp = -1;

		Program(int id) {
			this.id = id;
			modelViewMat = GL20.glGetUniformLocation(id, "ModelViewMat");
			projMat = GL20.glGetUniformLocation(id, "ProjMat");
			fogShapeLoc = GL20.glGetUniformLocation(id, "FogShape");
			fogStartLoc = GL20.glGetUniformLocation(id, "FogStart");
			fogEndLoc = GL20.glGetUniformLocation(id, "FogEnd");
			fogColorLoc = GL20.glGetUniformLocation(id, "FogColor");
			light0Loc = GL20.glGetUniformLocation(id, "Light0_Direction");
			light1Loc = GL20.glGetUniformLocation(id, "Light1_Direction");
			viewScaleLoc = GL20.glGetUniformLocation(id, "ViewScale");
			textureMatLoc = GL20.glGetUniformLocation(id, "TextureMat");
			glintAlphaLoc = GL20.glGetUniformLocation(id, "GlintAlpha");
		}

		// The program must be current.
		void sendFrameUniforms() {
			try (MemoryStack stack = MemoryStack.stackPush()) {
				FloatBuffer buffer = stack.mallocFloat(16);
				GL20.glUniformMatrix4fv(modelViewMat, false, modelView.get(buffer));
				GL20.glUniformMatrix4fv(projMat, false, projection.get(buffer));
			}
			GL20.glUniform1i(fogShapeLoc, fogShape);
			GL20.glUniform1f(fogStartLoc, fogStart);
			GL20.glUniform1f(fogEndLoc, fogEnd);
			GL20.glUniform4f(fogColorLoc, fogRed, fogGreen, fogBlue, fogAlpha);
			GL20.glUniform3f(light0Loc, light0.x, light0.y, light0.z);
			GL20.glUniform3f(light1Loc, light1.x, light1.y, light1.z);
			GL20.glUniform1f(glintAlphaLoc, RenderSystem.getShaderGlintAlpha());
		}
	}

	private static Program bound;

	// The scrolling texture matrix of the glint layer whose pipeline was bound last.
	static void textureMatrix(Matrix4f matrix) {
		try (MemoryStack stack = MemoryStack.stackPush()) {
			GL20.glUniformMatrix4fv(bound.textureMatLoc, false, matrix.get(stack.mallocFloat(16)));
		}
	}

	private static String read(ResourceLocation id) throws IOException {
		var resource = Minecraft.getInstance().getResourceManager().getResource(id);
		if (resource.isEmpty()) throw new IOException("missing shader resource " + id);
		try (InputStream in = resource.get().open()) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
	}

	private static int compileShader(int type, String source, String name) throws IOException {
		int shader = GL20.glCreateShader(type);
		GL20.glShaderSource(shader, source);
		GL20.glCompileShader(shader);
		if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
			String log = GL20.glGetShaderInfoLog(shader);
			GL20.glDeleteShader(shader);
			throw new IOException("could not compile " + name + ": " + log);
		}
		return shader;
	}

	// The defines go right after the #version line, which has to stay first.
	private static String withDefines(String source, String defines) {
		int eol = source.indexOf('\n');
		return source.substring(0, eol + 1) + defines + source.substring(eol + 1);
	}

	private static Program programFor(String defines) {
		Program known = PROGRAMS.get(defines);
		if (known != null) return known;
		int vertex = 0;
		int fragment = 0;
		int program = 0;
		try {
			vertex = compileShader(GL20.GL_VERTEX_SHADER, withDefines(read(VERTEX_SOURCE), defines), "display_instanced_gl.vsh");
			fragment = compileShader(GL20.GL_FRAGMENT_SHADER, withDefines(read(FRAGMENT_SOURCE), defines), "display_instanced_gl.fsh");
			program = GL20.glCreateProgram();
			GL20.glAttachShader(program, vertex);
			GL20.glAttachShader(program, fragment);
			for (int a = 0; a < ATTRIBUTES.length; a++) GL20.glBindAttribLocation(program, a, ATTRIBUTES[a]);
			GL20.glLinkProgram(program);
			if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
				throw new IOException("link failed: " + GL20.glGetProgramInfoLog(program));
			}
			GL20.glDetachShader(program, vertex);
			GL20.glDetachShader(program, fragment);

			// Sampler units never change. Bind to set them, then put back what was bound: vanilla's encoder
			// does not know about this program and would skip the rebind of its own.
			int previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
			GlApi._glUseProgram(program);
			GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler0"), 0);
			GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler1"), 1);
			GL20.glUniform1i(GL20.glGetUniformLocation(program, "Sampler2"), 2);
			GlApi._glUseProgram(previous);

			Program result = new Program(program);
			PROGRAMS.put(defines, result);
			return result;
		} catch (Throwable t) {
			LOGGER.error("Could not build the instancing shader for [{}]", defines.replace('\n', ' '), t);
			if (program != 0) GL20.glDeleteProgram(program);
			return null;
		} finally {
			if (vertex != 0) GL20.glDeleteShader(vertex);
			if (fragment != 0) GL20.glDeleteShader(fragment);
		}
	}

	// ------------------------------------------------------------------ pipelines

	// One layer's draw state: a program and the raster state of the vanilla layer it copies.
	public static final class Handle {
		private final Program program;
		private final boolean cull;
		private final Optional<BlendFunction> blend;
		private final boolean writeColor;
		private final boolean writeAlpha;
		private final Raster.DepthStencilState depth;

		Handle(Program program, RenderLayerInfo.PipelineKey key) {
			this.program = program;
			this.cull = key.cull();
			this.blend = key.colorTarget().blendFunction();
			this.writeColor = key.colorTarget().writeColor();
			this.writeAlpha = key.colorTarget().writeAlpha();
			this.depth = key.depth();
		}

		public void bind() {
			GlApi._glUseProgram(program.id);
			bound = program;
			if (program.stamp != frame) {
				program.sendFrameUniforms();
				program.stamp = frame;
			}
			boolean viewScaled = depth != null && Float.isInfinite(depth.biasScale());
			GL20.glUniform1f(program.viewScaleLoc, viewScaled ? depth.biasConstant() : 1.0F);
			if (blend.isPresent()) {
				BlendFunction f = blend.get();
				GlApi._enableBlend();
				GlApi._blendFuncSeparate(
						GlConv.src(f, false), GlConv.dst(f, false), GlConv.src(f, true), GlConv.dst(f, true));
			} else {
				GlApi._disableBlend();
			}
			GlApi._colorMask(writeColor, writeColor, writeColor, writeAlpha);
			if (depth == null || depth.function() == DepthTestFunction.NO_DEPTH_TEST) {
				GlApi._disableDepthTest();
			} else {
				GlApi._enableDepthTest();
				GlApi._depthFunc(GlConv.depth(depth.function()));
				GlApi._depthMask(depth.writeDepth());
				if (!viewScaled && (depth.biasScale() != 0.0F || depth.biasConstant() != 0.0F)) {
					GlApi._polygonOffset(depth.biasScale(), depth.biasConstant());
					GlApi._enablePolygonOffset();
				} else {
					GlApi._disablePolygonOffset();
				}
			}
			if (cull) GlApi._enableCull();
			else GlApi._disableCull();
		}
	}

	public static Handle compile(RenderLayerInfo.PipelineKey key) {
		StringBuilder defines = new StringBuilder();
		if (key.alphaCutout() > 0.0F) defines.append("#define ALPHA_CUTOUT ").append(key.alphaCutout()).append('\n');
		if (key.alphaCutoutAfterTint()) defines.append("#define ALPHA_CUTOUT_AFTER_TINT\n");
		if (key.intensityTexture()) defines.append("#define INTENSITY_TEXTURE\n");
		if (!key.textured()) defines.append("#define NO_TEXTURE\n");
		if (key.cardinalLighting()) defines.append("#define CARDINAL_LIGHTING\n");
		if (key.emissive()) defines.append("#define EMISSIVE\n");
		if (key.noOverlay()) defines.append("#define NO_OVERLAY\n");
		if (key.perFaceLighting()) defines.append("#define PER_FACE_LIGHTING\n");
		if (key.glint()) defines.append("#define GLINT_PASS\n");
		Program program = programFor(defines.toString());
		return program == null ? null : new Handle(program, key);
	}

	// ------------------------------------------------------------------ one draw

	private static final int TEXTURE0 = 0x84C0;
	private static final int ACTIVE_TEXTURE = 0x84E0;
	private static final int BLEND_DST_RGB = 0x80C8;
	private static final int BLEND_SRC_RGB = 0x80C9;
	private static final int BLEND_DST_ALPHA = 0x80CA;
	private static final int BLEND_SRC_ALPHA = 0x80CB;

	private static int previousProgram;
	private static int previousVao;
	private static int previousUnit;
	private static final int[] previousTextures = new int[3];
	private static boolean prevBlend;
	private static boolean prevDepthTest;
	private static boolean prevCull;
	private static boolean prevDepthMask;
	private static boolean prevOffset;
	private static final boolean[] prevColorMask = new boolean[4];
	private static int prevDepthFunc;
	private static int prevSrcRgb;
	private static int prevDstRgb;
	private static int prevSrcAlpha;
	private static int prevDstAlpha;
	private static float prevOffsetFactor;
	private static float prevOffsetUnits;

	// Records what is live, sends this frame's matrices, fog and lights, and binds overlay and lightmap.
	public static void begin(GpuTextureView overlay, GpuTextureView lightmap) {
		frame++;
		previousProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
		previousVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
		previousUnit = GL11.glGetInteger(ACTIVE_TEXTURE);
		for (int unit = 0; unit < 3; unit++) {
			GlApi._activeTexture(TEXTURE0 + unit);
			previousTextures[unit] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		}
		prevBlend = GL11.glIsEnabled(GL11.GL_BLEND);
		prevDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		prevCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		prevOffset = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
		prevDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		prevDepthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		prevSrcRgb = GL11.glGetInteger(BLEND_SRC_RGB);
		prevDstRgb = GL11.glGetInteger(BLEND_DST_RGB);
		prevSrcAlpha = GL11.glGetInteger(BLEND_SRC_ALPHA);
		prevDstAlpha = GL11.glGetInteger(BLEND_DST_ALPHA);
		prevOffsetFactor = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_FACTOR);
		prevOffsetUnits = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_UNITS);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			ByteBuffer mask = stack.malloc(4);
			GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, mask);
			for (int i = 0; i < 4; i++) prevColorMask[i] = mask.get(i) != 0;
		}

		modelView.set(RenderSystem.getModelViewMatrix());
		projection.set(RenderSystem.getProjectionMatrix());
		Vector3f[] lights = GlConv.lights();
		light0.set(lights[0]);
		light1.set(lights[1]);
		float[] fog = FOG;
		GlConv.fog(fog);
		fogShape = (int) fog[0];
		fogStart = fog[1];
		fogEnd = fog[2];
		fogRed = fog[3];
		fogGreen = fog[4];
		fogBlue = fog[5];
		fogAlpha = fog[6];

		bind(1, overlay);
		bind(2, lightmap);
	}

	public static void bind(int unit, GpuTextureView view) {
		GlApi._activeTexture(TEXTURE0 + unit);
		GlApi._bindTexture(view.glId);
		view.flush();
	}

	public static void end() {
		GlApi._glBindVertexArray(previousVao);
		GlApi._glUseProgram(previousProgram);
		for (int unit = 2; unit >= 0; unit--) {
			GlApi._activeTexture(TEXTURE0 + unit);
			GlApi._bindTexture(previousTextures[unit]);
		}
		GlApi._activeTexture(previousUnit);
		if (prevBlend) GlApi._enableBlend();
		else GlApi._disableBlend();
		GlApi._blendFuncSeparate(prevSrcRgb, prevDstRgb, prevSrcAlpha, prevDstAlpha);
		if (prevDepthTest) GlApi._enableDepthTest();
		else GlApi._disableDepthTest();
		GlApi._depthFunc(prevDepthFunc);
		GlApi._depthMask(prevDepthMask);
		if (prevCull) GlApi._enableCull();
		else GlApi._disableCull();
		if (prevOffset) GlApi._enablePolygonOffset();
		else GlApi._disablePolygonOffset();
		GlApi._polygonOffset(prevOffsetFactor, prevOffsetUnits);
		GlApi._colorMask(prevColorMask[0], prevColorMask[1], prevColorMask[2], prevColorMask[3]);
	}
}
*///?}
