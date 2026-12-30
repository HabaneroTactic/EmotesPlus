package io.github.habanerotactic.emotesplus;

import io.github.habanerotactic.emotesplus.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

// emotes in minecraft's own font, the way they look in chat
final class Draw {

	private Draw() {
	}

	// whole multiples only, otherwise the pixels go uneven
	private static float times(float scale) {
		return Math.max(1, (int) (scale * 2)) / scale;
	}

	static int width(String text, float scale) {
		return (int) Math.ceil(Minecraft.getInstance().font.width(Component.literal(text)) * times(scale));
	}

	static void emote(String text, int x, int middle, float scale) {
		var g = Ui.graphics();
		float times = times(scale);
		g.pose().pushMatrix();
		g.pose().translate(Math.round(x * scale) / scale, Math.round((middle - 4 * times) * scale) / scale);
		g.pose().scale(times, times);
		g.text(Minecraft.getInstance().font, Component.literal(text), 0, 0, -1, true);
		g.pose().popMatrix();
	}

	static void centred(String text, int centre, int middle, float scale) {
		emote(text, centre - width(text, scale) / 2, middle, scale);
	}

	// for ones too long for their box
	static String cut(String text, int width, float scale) {
		if (width(text, scale) <= width) {
			return text;
		}
		while (!text.isEmpty() && width(text + "...", scale) > width) {
			text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
		}
		return text + "...";
	}

}
