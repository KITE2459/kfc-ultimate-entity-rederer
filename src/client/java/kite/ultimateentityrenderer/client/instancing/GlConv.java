package kite.ultimateentityrenderer.client.instancing;

//? if >=1.21.5 && <1.21.6 {
/*import com.mojang.blaze3d.opengl.GlConst;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;

// What differs between the two versions the raw GL draw runs on, in one place.
final class GlConv {
	private GlConv() {
	}

	static int src(BlendFunction f, boolean alpha) {
		return GlConst.toGl(alpha ? f.sourceAlpha() : f.sourceColor());
	}

	static int dst(BlendFunction f, boolean alpha) {
		return GlConst.toGl(alpha ? f.destAlpha() : f.destColor());
	}

	static int depth(DepthTestFunction f) {
		return GlConst.toGl(f);
	}

	static Vector3f[] lights() {
		return RenderSystem.getShaderLights();
	}

	// shape (1 cylinder), start, end, then the colour
	static void fog(float[] out) {
		var fog = RenderSystem.getShaderFog();
		out[0] = fog.shape() == com.mojang.blaze3d.shaders.FogShape.CYLINDER ? 1 : 0;
		out[1] = fog.start();
		out[2] = fog.end();
		out[3] = fog.red();
		out[4] = fog.green();
		out[5] = fog.blue();
		out[6] = fog.alpha();
	}
}
*///?} else if >=1.21.2 && <1.21.5 {
/*import kite.ultimateentityrenderer.client.mixin.RenderSystemAccessor;
import org.joml.Vector3f;

final class GlConv {
	private GlConv() {
	}

	static int src(BlendFunction f, boolean alpha) {
		return alpha ? f.sourceAlpha() : f.sourceColor();
	}

	static int dst(BlendFunction f, boolean alpha) {
		return alpha ? f.destAlpha() : f.destColor();
	}

	static int depth(DepthTestFunction f) {
		return f.gl;
	}

	static Vector3f[] lights() {
		return RenderSystemAccessor.dro$lights();
	}

	static void fog(float[] out) {
		var fog = com.mojang.blaze3d.systems.RenderSystem.getShaderFog();
		out[0] = fog.shape() == com.mojang.blaze3d.shaders.FogShape.CYLINDER ? 1 : 0;
		out[1] = fog.start();
		out[2] = fog.end();
		out[3] = fog.red();
		out[4] = fog.green();
		out[5] = fog.blue();
		out[6] = fog.alpha();
	}

	static int lightmapId(net.minecraft.client.Minecraft client) {
		return ((kite.ultimateentityrenderer.client.mixin.LightTextureAccessor) (Object) client.gameRenderer.lightTexture()).dro$target().getColorTextureId();
	}
}
*///?} else if >=1.21 && <1.21.2 {
/*import kite.ultimateentityrenderer.client.mixin.RenderSystemAccessor;
import org.joml.Vector3f;

final class GlConv {
	private GlConv() {
	}

	static int src(BlendFunction f, boolean alpha) {
		return alpha ? f.sourceAlpha() : f.sourceColor();
	}

	static int dst(BlendFunction f, boolean alpha) {
		return alpha ? f.destAlpha() : f.destColor();
	}

	static int depth(DepthTestFunction f) {
		return f.gl;
	}

	static Vector3f[] lights() {
		return RenderSystemAccessor.dro$lights();
	}

	static void fog(float[] out) {
		out[0] = com.mojang.blaze3d.systems.RenderSystem.getShaderFogShape() == com.mojang.blaze3d.shaders.FogShape.CYLINDER ? 1 : 0;
		out[1] = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
		out[2] = com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
		float[] color = com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor();
		out[3] = color[0];
		out[4] = color[1];
		out[5] = color[2];
		out[6] = color[3];
	}

	static int lightmapId(net.minecraft.client.Minecraft client) {
		return ((kite.ultimateentityrenderer.client.mixin.LightTextureAccessor) (Object) client.gameRenderer.lightTexture()).dro$texture().getId();
	}
}
*///?}
