package io.github.habanerotactic.emotesplus;

import io.github.habanerotactic.emotesplus.ui.Ui;
import io.github.habanerotactic.emotesplus.ui.UiEase;
import io.github.habanerotactic.emotesplus.ui.UiWidgets;
import io.github.habanerotactic.emotesplus.ui.UiWindow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

// from mod menu, the gear in the picker, or /myemotes settings
public class SettingsScreen extends Screen {

	private static final int WIDTH = 520;
	private static final int HEIGHT = 396;
	private static final int RIGHT = WIDTH - 32;
	private static final int FIRST = 92;
	private static final int ROW = 52;
	private static final String[][] ROWS = {
			{"Swap codes", "Turns o/ into the emote when you press enter"},
			{"Suggestions", "The list that comes up when you type :"},
			{"Picker size", "Or scroll on the bar at the top of it"},
			{"Suggestions size", "How big that list is"},
			{"Picker position", "Drag it by the bar at the top"},
			{"Your emotes", "Add and delete your own"}};

	// what was in the chat box, null if it wasn't opened from there
	private final String draft;
	private final Screen parent;
	private final UiWindow window = new UiWindow(WIDTH, HEIGHT);
	private final UiEase opening = new UiEase(60, 1);
	private UiWidgets.TextButton reset;

	public SettingsScreen(String draft, Screen parent) {
		super(Component.literal("Emotes++ settings"));
		this.draft = draft;
		this.parent = parent;
	}

	@Override
	protected void init() {
		Ui.forgetText();
		window.centre(width, height);
		int y = FIRST;
		addRenderableWidget(new UiWidgets.Toggle(window, RIGHT, y, "Swap codes", Config.replace, on -> Config.replace = on));
		addRenderableWidget(new UiWidgets.Toggle(window, RIGHT, y += ROW, "Suggestions", Config.suggestions, on -> Config.suggestions = on));
		// the picker sits above the chat bar, which is 14 high
		size(y += ROW, "Picker size", Config.pickerSize, Picker.biggest(width, height - 16), i -> Config.pickerSize = sizeAt(i));
		size(y += ROW, "Suggestions size", Config.listSize, Ui.guiScale() * 1.5F, i -> Config.listSize = sizeAt(i));
		reset = addRenderableWidget(new UiWidgets.TextButton(window, RIGHT - 80, (y += ROW) - 13, 80, 26, "Reset", Ui.Face.BODY, false, () -> {
			Config.pickerX = Config.pickerY = -1;
			reset.active = false;
		}));
		reset.active = Config.pickerMoved();
		addRenderableWidget(new UiWidgets.TextButton(window, RIGHT - 80, y + ROW - 13, 80, 26, "Open", Ui.Face.BODY, false,
				() -> minecraft.gui.setScreen(new MyEmotesScreen(null, this))));
		addRenderableWidget(new UiWidgets.TextButton(window, WIDTH - 98, 10, 84, 28, "Done", Ui.Face.HEAD, true, this::onClose));
	}

	// one step on the slider is one sharp size
	private void size(int y, String name, float now, float most, IntConsumer set) {
		int steps = 1;
		while (steps < Ui.sizes() - 1 && Ui.size(steps + 1) <= most) {
			steps++;
		}
		addRenderableWidget(new UiWidgets.Slider(window, RIGHT - 74 - 120, y, 120, name, 0, steps, 1, Ui.sizeIndex(Ui.guiScale() / 2 * now),
				i -> Math.round(Ui.size(i) / Ui.snap(Ui.guiScale() / 2) * 100) + "%", set));
	}

	private static float sizeAt(int index) {
		return Ui.size(index) / (Ui.guiScale() / 2);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		Ui.pushScreen(graphics, opening.to(0));
		window.begin(graphics);
		Ui.box(0, 0, WIDTH, HEIGHT, 8, 0xFF12161B);
		Ui.round(2, 2, WIDTH - 4, 44, 6, 0xFF191F26);
		Ui.fill(2, 46, WIDTH - 4, 2, Ui.EDGE);
		Ui.text(Ui.Face.TITLE, "Emotes++", 18, 32, Ui.TEXT);
		Ui.box(12, 58, WIDTH - 24, HEIGHT - 70, 8, Ui.CARD);
		int y = FIRST;
		for (String[] row : ROWS) {
			if (y > FIRST) {
				Ui.fill(26, y - ROW / 2, WIDTH - 52, 2, Ui.LINE);
			}
			Ui.text(row[0], 32, y - 4, Ui.TEXT);
			Ui.text(row[1], 32, y + 14, Ui.DIM);
			y += ROW;
		}
		Ui.end();
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.pose().popMatrix();
	}

	@Override
	public void removed() {
		Config.save();
	}

	@Override
	public void onClose() {
		if (draft == null) {
			minecraft.gui.setScreen(parent);
			return;
		}
		Picker.open(false);
		minecraft.gui.setScreen(new ChatScreen(draft, false));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

}
