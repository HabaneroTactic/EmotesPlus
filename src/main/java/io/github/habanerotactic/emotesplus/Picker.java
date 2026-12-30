package io.github.habanerotactic.emotesplus;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.habanerotactic.emotesplus.Emotes.Emote;
import io.github.habanerotactic.emotesplus.ui.Ui;
import io.github.habanerotactic.emotesplus.ui.UiEase;
import io.github.habanerotactic.emotesplus.ui.UiWindow;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// the smiley in the chat bar, its panel, and the list that comes up when you type a colon.
// not real widgets, clicking one of those would take the cursor out of the chat box
public final class Picker {

	private static final Pattern TYPING = Pattern.compile("(?<![\\p{L}\\p{N}:]):[\\p{L}\\p{N}_-]+:?$");
	private static final int WIDTH = 612;
	private static final int HEIGHT = 326;
	private static final int ROW = 26;

	private record Spot(int x, int y, int w, int h, String tip, Runnable click) {
		boolean has(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	private static boolean open;
	private static boolean showMine;

	private final ChatScreen screen;
	private final EditBox input;
	private final UiWindow button = new UiWindow(24, 24);
	private final UiWindow panel = new UiWindow(WIDTH, HEIGHT);
	private final UiWindow popup = new UiWindow(0, 0);
	private final List<Spot> spots = new ArrayList<>();
	private final List<Emote> small = new ArrayList<>();
	private final List<Emote> faces = new ArrayList<>();
	private int scroll;

	// 0 = down behind the chat bar, 1 = up
	private final UiEase shown = new UiEase(55, 0);
	private final UiEase highlight = new UiEase(50);
	private final UiEase page = new UiEase(55);
	private final UiEase knob = new UiEase(45);
	private final Map<String, UiEase> hovers = new HashMap<>();
	private final UiEase popupShown = new UiEase(40);
	private final UiEase chosenRow = new UiEase(30);

	private List<Emote> matches = List.of();
	private String lastTyped = "";
	private int typedFrom;
	private int chosen;
	private int popupWidth;

	// how low the panel can go
	private final float bottom;
	private boolean dragging;
	private double grabX;
	private double grabY;
	private double scrolled;

	Picker(ChatScreen screen) {
		this.screen = screen;
		input = (EditBox) screen.children().stream().filter(EditBox.class::isInstance).findFirst().orElse(null);
		if (input == null) {
			bottom = 0;
			return;
		}
		float bar = Ui.snap(Ui.guiScale() / 2);
		button.scale = bar;
		button.x = screen.width - 2 - 24 * button.perUnit();
		button.y = screen.height - 2 - 24 * button.perUnit();
		input.setWidth(Math.min(input.getWidth(), (int) button.x - input.getX() - 2));
		bottom = Math.min(button.y, input.getY() - 2);
		layout();
		popup.scale = Ui.snap(Ui.guiScale() / 2 * Config.listSize);
		for (Emote emote : Emotes.HYPIXEL) {
			if (!emote.code().equals(":s:")) {
				(Draw.width(emote.text(), 1) <= 48 && !emote.code().equals(":dog:") ? small : faces).add(emote);
			}
		}
		ScreenEvents.remove(screen).register(s -> open = false);
		ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, delta) -> draw(graphics, mouseX, mouseY));
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> !click(event));
		ScreenMouseEvents.allowMouseDrag(screen).register((s, event, dx, dy) -> !drag(event));
		ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !release());
		ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, across, up) -> !scroll(x, y, up));
		ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> !key(event));
	}

	// biggest the panel can be without going off the screen, in real pixels per unit
	static float biggest(float screenWidth, float bottom) {
		return Math.min((screenWidth - 4) / WIDTH, (bottom - 2) / (HEIGHT + 6)) * Ui.guiScale();
	}

	private void layout() {
		float most = biggest(screen.width, bottom);
		float scale = Ui.snap(Ui.guiScale() / 2 * Config.pickerSize);
		while (scale > most && scale > 1) {
			scale = Ui.step(scale, -1);
		}
		panel.scale = Math.min(scale, most);
		float w = WIDTH * panel.perUnit();
		float h = HEIGHT * panel.perUnit();
		if (Config.pickerMoved()) {
			panel.x = Math.clamp(Config.pickerX * screen.width, 0, Math.max(0, screen.width - w));
			panel.y = Math.clamp(Config.pickerY * screen.height, 0, Math.max(0, bottom - 2 - h));
		} else {
			panel.x = screen.width - 2 - w;
			panel.y = bottom - 6 * panel.perUnit() - h;
		}
	}

	private void moveTo(double x, double y) {
		Config.pickerX = (float) Math.clamp(x / screen.width, 0, 1);
		Config.pickerY = (float) Math.clamp(y / screen.height, 0, 1);
		layout();
	}

	private boolean drag(MouseButtonEvent event) {
		if (dragging) {
			moveTo(event.x() - grabX, event.y() - grabY);
		}
		return dragging;
	}

	private boolean release() {
		boolean was = dragging;
		dragging = false;
		if (was) {
			Config.save();
		}
		return was;
	}

	private void resize(double mouseX, double mouseY, int direction) {
		float scale = Ui.step(panel.scale, direction);
		if (scale > biggest(screen.width, bottom)) {
			return;
		}
		double x = panel.unitX(mouseX);
		double y = panel.unitY(mouseY);
		Config.pickerSize = scale / (Ui.guiScale() / 2);
		layout();
		if (Config.pickerMoved()) {
			// what's under the mouse stays under it
			moveTo(mouseX - x * panel.perUnit(), mouseY - y * panel.perUnit());
		}
		Config.save();
	}

	public static void open(boolean mine) {
		open = true;
		showMine = mine;
	}

	public static boolean isOpen() {
		return open;
	}

	private void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.nextStratum();
		boolean over = overButton(mouseX, mouseY);
		button.begin(graphics);
		// starts see-through
		Ui.round(0, 0, 24, 24, 6, fade("smile", open || over, Ui.BUTTON & 0xFFFFFF, open ? Ui.ACCENT_BG : Ui.BUTTON));
		Ui.icon("smile", 3, 3, 18, open || over ? -1 : 0xFFC8C8C8);
		Ui.end();
		float up = shown.to(open ? 1 : 0);
		if (up > 0) {
			drawPanel(graphics, mouseX, mouseY, up);
		} else {
			drawMatches(graphics, mouseX, mouseY);
		}
	}

	private int fade(String name, boolean on, int from, int to) {
		return Ui.mix(from, to, hovers.computeIfAbsent(name, n -> new UiEase(35)).to(on ? 1 : 0));
	}

	private void setPage(boolean mine) {
		if (showMine != mine) {
			page.jump(mine ? 1 : -1);
			scroll = 0;
		}
		showMine = mine;
	}

	private void drawPanel(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float up) {
		double mx = panel.unitX(mouseX);
		double my = panel.unitY(mouseY);
		spots.clear();
		panel.begin(graphics);
		if (up < 1) {
			graphics.enableScissor(0, 0, WIDTH, HEIGHT + 4);
		}
		Ui.push(0, (1 - up) * (HEIGHT + 4));
		Ui.box(0, 0, WIDTH, HEIGHT, 8, Ui.PANEL);
		Ui.text(Ui.Face.TITLE, "Emotes", 18, 32, Ui.TEXT);
		int x = 130;
		int second = tab("Hypixel", x, mx, my, () -> setPage(false));
		int end = tab("Yours", second, mx, my, () -> setPage(true));
		float at = highlight.to(showMine ? 1 : 0);
		int first = second - 6 - x;
		Ui.push(at * (second - x), 0);
		Ui.box(x, 10, Math.round(first + (end - 6 - second - first) * at), 28, 6, Ui.ACCENT_BG);
		Ui.pop();
		Ui.textCentre(Ui.Face.BODY, "Hypixel", x + first / 2, 28, Ui.TEXT);
		Ui.textCentre(Ui.Face.BODY, "Yours", second + (end - 6 - second) / 2, 28, Ui.TEXT);
		int gear = WIDTH - 42;
		spots.add(new Spot(gear, 10, 28, 28, "Settings", () -> Minecraft.getInstance().gui.setScreen(new SettingsScreen(input.getValue(), null))));
		Ui.box(gear, 10, 28, 28, 6, fade("settings", spots.getLast().has(mx, my), Ui.BUTTON, Ui.BUTTON_HOVER));
		Ui.icon("settings", gear + 2, 12, 24);
		int add = gear - 86;
		button("+ Add", add, 10, 80, mx, my, () -> Minecraft.getInstance().gui.setScreen(new MyEmotesScreen(input.getValue(), null)));
		int swap = add - 164;
		Spot toggle = new Spot(swap, 10, 156, 28, "Swaps codes you type, like o/ and :star:, when you press enter", () -> {
			Config.replace = !Config.replace;
			Config.save();
		});
		spots.add(toggle);
		Ui.text("Swap codes", swap + 12, 28, Ui.DIM);
		float on = knob.to(Config.replace ? 1 : 0);
		Ui.box(swap + 112, 13, 40, 22, 6, Ui.mix(Ui.BUTTON, Ui.ACCENT_BG, on));
		Ui.push(on * 18, 0);
		Ui.fill(swap + 118, 19, 10, 10, Ui.mix(0xFF8B97A3, 0xFFD9FFEC, on));
		Ui.pop();
		Ui.fill(2, 48, WIDTH - 4, 2, Ui.EDGE);
		graphics.enableScissor(2, 50, WIDTH - 2, HEIGHT - 2);
		Ui.push(page.to(0) * 60, 0);
		if (showMine) {
			grid(Config.mine, 60, 3, 7, scroll, mx, my);
			if (Config.mine.isEmpty()) {
				Ui.textCentre(Ui.Face.HEAD, "Nothing here yet", WIDTH / 2, 170, Ui.TEXT);
				Ui.textCentre(Ui.Face.BODY, "Press + Add to make your own", WIDTH / 2, 194, Ui.DIM);
			}
		} else {
			grid(small, 60, 9, 2, 0, mx, my);
			Ui.fill(14, 138, WIDTH - 28, 2, Ui.LINE);
			grid(faces, 148, 3, 5, 0, mx, my);
		}
		Ui.pop();
		graphics.disableScissor();
		if (!dragging && overBar(mx, my) && mx < 120) {
			int percent = Math.round(panel.scale / Ui.snap(Ui.guiScale() / 2) * 100);
			Ui.tooltip(List.of("Size: " + percent + "%", "Drag to move, scroll to resize", "Right click to put it back"), Ui.ACCENT, (int) mx, (int) my, WIDTH, HEIGHT + 24);
		}
		for (Spot spot : spots) {
			if (spot.tip != null && spot.has(mx, my)) {
				Ui.tooltip(Ui.wrap(spot.tip, 300), Ui.TEXT, (int) mx, (int) my, WIDTH, HEIGHT + 24);
			}
		}
		Ui.pop();
		if (up < 1) {
			graphics.disableScissor();
		}
		Ui.end();
	}

	private void grid(List<Emote> list, int top, int columns, int rows, int skip, double mx, double my) {
		int across = WIDTH - 28 + 6;
		int down = columns == 9 ? 38 : 35;
		for (int i = skip * columns; i < Math.min(list.size(), (skip + rows) * columns); i++) {
			Emote emote = list.get(i);
			int at = i - skip * columns;
			int left = at % columns * across / columns / 2 * 2;
			int right = (at % columns + 1) * across / columns / 2 * 2;
			Spot spot = new Spot(14 + left, top + at / columns * down, right - left - 6, down - 6, emote.code(), () -> insert(emote));
			spots.add(spot);
			Ui.box(spot.x, spot.y, spot.w / 2 * 2, spot.h / 2 * 2, 6, fade(emote.code(), spot.has(mx, my), Ui.CARD, Ui.BUTTON_HOVER));
			Draw.centred(Draw.cut(emote.text(), spot.w - 8, panel.scale), spot.x + spot.w / 2, spot.y + spot.h / 2, panel.scale);
		}
	}

	// just the back, the highlight goes between it and the text
	private int tab(String name, int x, double mx, double my, Runnable click) {
		int w = Ui.even(Ui.width(Ui.Face.BODY, name)) + 24;
		Spot spot = new Spot(x, 10, w, 28, null, click);
		spots.add(spot);
		Ui.box(x, 10, w, 28, 6, fade(name, spot.has(mx, my), Ui.BUTTON, Ui.BUTTON_HOVER));
		return x + w + 6;
	}

	private void button(String name, int x, int y, int w, double mx, double my, Runnable click) {
		Spot spot = new Spot(x, y, w, 28, null, click);
		spots.add(spot);
		Ui.box(x, y, w, 28, 6, fade(name, spot.has(mx, my), Ui.BUTTON, Ui.BUTTON_HOVER));
		Ui.textCentre(Ui.Face.BODY, name, x + w / 2, y + 18, Ui.TEXT);
	}

	private void findMatches() {
		String before = input.getValue().substring(0, input.getCursorPosition());
		if (before.equals(lastTyped)) {
			return;
		}
		lastTyped = before;
		chosen = 0;
		Matcher typing = TYPING.matcher(before);
		// commands have their own list
		if (Config.suggestions && typing.find() && !before.startsWith("/myemotes")) {
			typedFrom = typing.start();
			boolean wasEmpty = matches.isEmpty();
			matches = Emotes.search(typing.group(), 6);
			if (wasEmpty) {
				popupShown.jump(0);
				chosenRow.jump(0);
			}
		} else {
			matches = List.of();
		}
	}

	private void drawMatches(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		findMatches();
		if (matches.isEmpty()) {
			return;
		}
		Ui.measureAt(popup.scale);
		int emoteWidth = 0;
		int codeWidth = 0;
		for (Emote emote : matches) {
			emoteWidth = Math.max(emoteWidth, Math.min(260, Draw.width(emote.text(), popup.scale)));
			codeWidth = Math.max(codeWidth, Ui.width(Ui.Face.BODY, emote.code()));
		}
		popupWidth = Ui.even(emoteWidth + codeWidth) + 44;
		int h = matches.size() * ROW + 8;
		popup.x = Math.max(2, Math.min(input.getScreenX(typedFrom), screen.width - 2 - popupWidth * popup.perUnit()));
		popup.y = input.getY() - 4 - h * popup.perUnit();
		int hovered = matchAt(mouseX, mouseY);
		popup.begin(graphics);
		float up = popupShown.to(1);
		graphics.enableScissor(0, 0, popupWidth, h);
		Ui.push(0, (1 - up) * h);
		Ui.box(0, 0, popupWidth, h, 6, Ui.PANEL);
		if (hovered >= 0 && hovered != chosen) {
			Ui.round(4, 4 + hovered * ROW, popupWidth - 8, ROW, 4, Ui.BUTTON);
		}
		Ui.push(0, chosenRow.to(chosen) * ROW);
		Ui.round(4, 4, popupWidth - 8, ROW, 4, Ui.ACCENT_BG);
		Ui.pop();
		for (int i = 0; i < matches.size(); i++) {
			int y = 4 + i * ROW;
			Draw.emote(Draw.cut(matches.get(i).text(), 260, popup.scale), 14, y + ROW / 2, popup.scale);
			Ui.textRight(matches.get(i).code(), popupWidth - 14, y + 17, i == chosen ? Ui.TEXT : Ui.DIM);
		}
		Ui.pop();
		graphics.disableScissor();
		Ui.end();
	}

	private int matchAt(double mouseX, double mouseY) {
		double x = popup.unitX(mouseX);
		double y = popup.unitY(mouseY) - 4;
		return x >= 0 && x < popupWidth && y >= 0 && y < matches.size() * ROW ? (int) (y / ROW) : -1;
	}

	private void take(Emote emote) {
		String value = input.getValue();
		String after = value.substring(input.getCursorPosition());
		if (typedFrom + emote.plain().length() + after.length() > Emotes.LIMIT) {
			return;
		}
		input.setValue(value.substring(0, typedFrom) + emote.plain() + after);
		input.moveCursorTo(typedFrom + emote.plain().length(), false);
	}

	private void insert(Emote emote) {
		input.insertText(emote.plain());
	}

	private static boolean overBar(double mx, double my) {
		return mx >= 0 && mx < WIDTH && my >= 0 && my < 48;
	}

	private boolean overButton(double x, double y) {
		return x >= button.x && y >= button.y;
	}

	private boolean click(MouseButtonEvent event) {
		if (overButton(event.x(), event.y())) {
			open = !open;
			return true;
		}
		if (open) {
			double mx = panel.unitX(event.x());
			double my = panel.unitY(event.y());
			if (mx < 0 || my < 0 || mx >= WIDTH || my >= HEIGHT) {
				return false;
			}
			for (Spot spot : List.copyOf(spots)) {
				if (spot.has(mx, my)) {
					spot.click.run();
					return true;
				}
			}
			if (overBar(mx, my)) {
				if (event.button() == 1) {
					Config.resetPicker();
					layout();
					Config.save();
				} else {
					dragging = true;
					grabX = event.x() - panel.x;
					grabY = event.y() - panel.y;
				}
			}
			return true;
		}
		int match = matchAt(event.x(), event.y());
		if (match >= 0) {
			take(matches.get(match));
			return true;
		}
		return false;
	}

	private boolean scroll(double x, double y, double up) {
		if (!open || panel.unitX(x) < 0 || panel.unitX(x) >= WIDTH || panel.unitY(y) < 0 || panel.unitY(y) >= HEIGHT) {
			return false;
		}
		if (overBar(panel.unitX(x), panel.unitY(y))) {
			// trackpads send lots of tiny scrolls, so only one size per notch
			if (scrolled * up < 0) {
				scrolled = 0;
			}
			scrolled += Math.clamp(up, -1, 1);
			if (Math.abs(scrolled) >= 0.999) {
				resize(x, y, scrolled > 0 ? 1 : -1);
				scrolled = 0;
			}
			return true;
		}
		if (showMine) {
			int rows = (Config.mine.size() + 2) / 3;
			scroll = Math.clamp(scroll - (int) Math.signum(up), 0, Math.max(0, rows - 7));
		}
		return true;
	}

	private boolean key(KeyEvent event) {
		if (open && event.key() == InputConstants.KEY_ESCAPE) {
			open = false;
			return true;
		}
		findMatches();
		if (open || matches.isEmpty()) {
			return false;
		}
		switch (event.key()) {
			case InputConstants.KEY_TAB -> take(matches.get(chosen));
			case InputConstants.KEY_UP -> chosen = Math.floorMod(chosen - 1, matches.size());
			case InputConstants.KEY_DOWN -> chosen = (chosen + 1) % matches.size();
			default -> {
				return false;
			}
		}
		return true;
	}

}
