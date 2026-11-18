package kite.ultimateentityrenderer.client.cache;

//? if >=1.21.11 && <26.1 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.util.FormattedCharSequence;

// Text on 1.21.11: the font hands over glyphs and effects; the background quad is the first effect.
final class TextCapture {
	private TextCapture() {
	}

	static void submit(
			LayerBuffers buffers, PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow,
			Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor) {
		Font font = Minecraft.getInstance().font;
		Font.PreparedText text = font.prepareText(string, x, y, color, dropShadow, false, backgroundColor);
		org.joml.Matrix4f pose = poseStack.last().pose();
		text.visit(new Font.GlyphVisitor() {
			private boolean backgroundSeen = backgroundColor == 0;

			@Override
			public void acceptGlyph(TextRenderable.Styled glyph) {
				glyph.render(pose, buffers.getBuffer(glyph.renderType(displayMode)), lightCoords, false);
			}

			@Override
			public void acceptEffect(TextRenderable effect) {
				if (!backgroundSeen) {
					backgroundSeen = true;
					effect.render(pose, buffers.getBackgroundBuffer(effect.renderType(displayMode)), lightCoords, false);
					return;
				}
				effect.render(pose, buffers.getBuffer(effect.renderType(displayMode)), lightCoords, false);
			}
		});
	}
}
*///?} else if >=1.21.9 && <1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.util.FormattedCharSequence;

// Text on 1.21.9 and 1.21.10: one renderable type for glyphs and effects, and a shorter prepareText.
final class TextCapture {
	private TextCapture() {
	}

	static void submit(
			LayerBuffers buffers, PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow,
			Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor) {
		Font font = Minecraft.getInstance().font;
		Font.PreparedText text = font.prepareText(string, x, y, color, dropShadow, backgroundColor);
		org.joml.Matrix4f pose = poseStack.last().pose();
		text.visit(new Font.GlyphVisitor() {
			private boolean backgroundSeen = backgroundColor == 0;

			@Override
			public void acceptGlyph(TextRenderable glyph) {
				glyph.render(pose, buffers.getBuffer(glyph.renderType(displayMode)), lightCoords, false);
			}

			@Override
			public void acceptEffect(TextRenderable effect) {
				if (!backgroundSeen) {
					backgroundSeen = true;
					effect.render(pose, buffers.getBackgroundBuffer(effect.renderType(displayMode)), lightCoords, false);
					return;
				}
				effect.render(pose, buffers.getBuffer(effect.renderType(displayMode)), lightCoords, false);
			}
		});
	}
}
*///?}
