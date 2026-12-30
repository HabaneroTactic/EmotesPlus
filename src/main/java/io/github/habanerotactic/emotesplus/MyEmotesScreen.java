package io.github.habanerotactic.emotesplus;

import io.github.habanerotactic.emotesplus.Emotes.Emote;
import io.github.habanerotactic.emotesplus.ui.Ui;
import io.github.habanerotactic.emotesplus.ui.UiEase;
import io.github.habanerotactic.emotesplus.ui.UiWidgets;
import io.github.habanerotactic.emotesplus.ui.UiWindow;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

// add and delete your own
public class MyEmotesScreen extends Screen {

	private static final int WIDTH = 600;
	private static final int HEIGHT = 420;
	private static final int ROWS = 6;

	// what was in the chat box, null if it wasn't opened from there
	private final String draft;
	private final Screen parent;
	private final UiWindow window = new UiWindow(WIDTH, HEIGHT);
	private final UiEase opening = new UiEase(60, 1);
	private UiWidgets.TextField code;
	private UiWidgets.TextField text;
	private String problem;
	private int scroll;

	public MyEmotesScreen(String draft, Screen parent) {
		super(Component.literal("Your emotes"));
		this.draft = draft;
		this.parent = parent;
	}

	@Override
	protected void init() {
		String typedCode = code == null ? "" : code.getValue();
		String typedText = text == null ? "" : text.getValue();
		window.centre(width, height);
		code = addRenderableWidget(new UiWidgets.TextField(window, 188, 104, 170, "Code", typedCode, ":flower:", 32));
		text = addRenderableWidget(new UiWidgets.TextField(window, 466, 104, 268, "Emote", typedText, "Type or paste it here", 100));
		code.setResponder(s -> problem = null);
		text.setResponder(s -> problem = null);
		addRenderableWidget(new UiWidgets.TextButton(window, 476, 90, 106, 28, "Add", Ui.Face.BODY, true, this::add));
		addRenderableWidget(new UiWidgets.TextButton(window, WIDTH - 98, 12, 80, 28, "Done", Ui.Face.BODY, false, this::onClose));
		scroll = Math.clamp(scroll, 0, Math.max(0, Config.mine.size() - ROWS));
		for (int i = 0; i < Math.min(ROWS, Config.mine.size() - scroll); i++) {
			Emote emote = Config.mine.get(newest(i));
			addRenderableWidget(new UiWidgets.TextButton(window, WIDTH - 104, rowTop(i) + 4, 76, 26, "Delete", Ui.Face.BODY, false, () -> {
				Config.remove(emote.code());
				rebuildWidgets();
			}));
		}
	}

	@Override
	protected void setInitialFocus() {
		setInitialFocus(code);
	}

	private int newest(int row) {
		return Config.mine.size() - 1 - scroll - row;
	}

	private static int rowTop(int row) {
		return 188 + row * 36;
	}

	private void add() {
		problem = Config.add(code.getValue(), text.getValue());
		if (problem == null) {
			code.setValue("");
			text.setValue("");
			scroll = 0;
			rebuildWidgets();
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		Ui.pushScreen(graphics, opening.to(0));
		window.begin(graphics);
		Ui.box(0, 0, WIDTH, HEIGHT, 8, Ui.PANEL);
		Ui.text(Ui.Face.TITLE, "Your emotes", 18, 34, Ui.TEXT);
		Ui.fill(2, 52, WIDTH - 4, 2, Ui.EDGE);
		Ui.text("Code", 20, 80, Ui.DIM);
		Ui.text("Emote", 200, 80, Ui.DIM);
		String shown = Emotes.tidyText(text.getValue());
		String tidy = Emotes.tidyCode(code.getValue());
		if (problem != null) {
			Ui.text(problem, 20, 146, Ui.RED);
		} else if (!shown.isEmpty() || !tidy.isEmpty()) {
			String left = tidy.isEmpty() ? "Looks like" : tidy + " turns into";
			Ui.text(left, 20, 146, Ui.DIM);
			int x = 32 + Ui.width(Ui.Face.BODY, left);
			Draw.emote(Draw.cut(shown, WIDTH - 30 - x, window.scale), x, 142, window.scale);
		} else {
			Ui.text("A plain word gets colons added, so flower becomes :flower:", 20, 146, Ui.DIM);
		}
		Ui.fill(18, 168, WIDTH - 36, 2, Ui.LINE);
		if (Config.mine.isEmpty()) {
			Ui.textCentre(Ui.Face.HEAD, "Nothing here yet", WIDTH / 2, 290, Ui.DIM);
		}
		for (int i = 0; i < Math.min(ROWS, Config.mine.size() - scroll); i++) {
			Emote emote = Config.mine.get(newest(i));
			int y = rowTop(i);
			Ui.box(18, y, WIDTH - 36, 34, 6, Ui.CARD);
			Ui.text(Ui.cut(emote.code(), 160), 32, y + 21, Ui.ACCENT);
			Draw.emote(Draw.cut(emote.text(), 280, window.scale), 200, y + 17, window.scale);
		}
		Ui.end();
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.pose().popMatrix();
	}

	@Override
	public boolean mouseScrolled(double x, double y, double across, double up) {
		int to = Math.clamp(scroll - (int) Math.signum(up), 0, Math.max(0, Config.mine.size() - ROWS));
		if (to != scroll) {
			scroll = to;
			rebuildWidgets();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isConfirmation() && (getFocused() == code || getFocused() == text)) {
			add();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		if (draft == null) {
			minecraft.gui.setScreen(parent);
			return;
		}
		Picker.open(true);
		minecraft.gui.setScreen(new ChatScreen(draft, false));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

}
