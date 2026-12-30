package io.github.habanerotactic.emotesplus.selftest;

import com.mojang.blaze3d.platform.InputConstants;
import com.terraformersmc.modmenu.api.ModMenuApi;
import io.github.habanerotactic.emotesplus.*;
import io.github.habanerotactic.emotesplus.ui.UiWindow;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class SelfTest implements ClientModInitializer {

	private static final Logger LOG = LoggerFactory.getLogger("EmotesTest");
	private final long launched = System.currentTimeMillis();
	private final List<String> sent = new ArrayList<>();
	private boolean unknown;
	private int step;
	private String slide;
	private long start = launched;

	@Override
	public void onInitializeClient() {
		ClientSendMessageEvents.CHAT.register(sent::add);
		ClientSendMessageEvents.COMMAND.register(c -> sent.add("/" + c));
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register((m, o) -> unknown |= m.getString().contains("Unknown"));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				if (step < 99 && System.currentTimeMillis() - launched > 120_000) {
					throw new IllegalStateException("timed out");
				}
				run(mc);
			} catch (Throwable t) {
				LOG.error("TEST FAIL in step {}", step, t);
				step = 99;
				mc.stop();
			}
		});
	}

	private void next() {
		step++;
		start = System.currentTimeMillis();
	}

	private static void check(String what, boolean ok) {
		LOG.info("TEST {}: {}", ok ? "OK" : "FAIL", what);
	}

	private static void same(String what, String got, String want) {
		check(what + " -> " + got + (got.equals(want) ? "" : " but wanted " + want), got.equals(want));
	}

	private static void shot(Minecraft mc, String name) {
		Screenshot.grab(mc.gameDirectory, name + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> { });
	}

	private static EditBox input(Minecraft mc) {
		return (EditBox) mc.gui.screen().children().stream().filter(EditBox.class::isInstance).findFirst().orElseThrow();
	}

	private static void type(Minecraft mc, String text) {
		input(mc).setValue(text);
		input(mc).moveCursorToEnd(false);
	}

	// same path as the real keyboard: the fabric event first, then the screen
	private static void key(Minecraft mc, int key) {
		KeyEvent event = new KeyEvent(key, 0, 0);
		var screen = mc.gui.screen();
		if (ScreenKeyboardEvents.allowKeyPress(screen).invoker().allowKeyPress(screen, event)) {
			screen.keyPressed(event);
		}
	}

	private static void click(Minecraft mc, double x, double y) {
		MouseButtonEvent event = new MouseButtonEvent(x, y, new MouseButtonInfo(0, 0));
		var screen = mc.gui.screen();
		if (ScreenMouseEvents.allowMouseClick(screen).invoker().allowMouseClick(screen, event)) {
			screen.mouseClicked(event, false);
		}
	}

	private static void press(Minecraft mc, String name) {
		AbstractWidget w = (AbstractWidget) mc.gui.screen().children().stream()
				.filter(c -> c instanceof AbstractWidget a && a.getMessage().getString().equals(name)).findFirst().orElseThrow();
		click(mc, w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0);
	}

	private static void mouse(Minecraft mc, double x, double y) throws Exception {
		double gui = mc.getWindow().getGuiScale();
		for (String[] names : new String[][] {{"xpos", "ypos"}}) {
			var fx = net.minecraft.client.MouseHandler.class.getDeclaredField(names[0]);
			var fy = net.minecraft.client.MouseHandler.class.getDeclaredField(names[1]);
			fx.setAccessible(true);
			fy.setAccessible(true);
			fx.setDouble(mc.mouseHandler, x * gui * mc.getWindow().getScreenWidth() / mc.getWindow().getWidth());
			fy.setDouble(mc.mouseHandler, y * gui * mc.getWindow().getScreenHeight() / mc.getWindow().getHeight());
		}
	}

	private void send(Minecraft mc, String typed, String want) {
		sent.clear();
		mc.gui.setScreen(new ChatScreen("", false));
		type(mc, typed);
		key(mc, InputConstants.KEY_RETURN);
		same("sending " + typed, sent.isEmpty() ? "nothing" : sent.getFirst(), want);
	}

	private static float ease(Object of, String name) throws ReflectiveOperationException {
		var field = of.getClass().getDeclaredField(name);
		field.setAccessible(true);
		var value = field.get(of).getClass().getDeclaredField("value");
		value.setAccessible(true);
		return value.getFloat(field.get(of));
	}

	private void sliding(Minecraft mc, String name, Object of) throws ReflectiveOperationException {
		shot(mc, "slide-" + name);
		float at = ease(of, name);
		check(name + " slides (" + at + ")", at > 0 && at < 1);
	}

	private void run(Minecraft mc) throws Exception {
		// a tick or two after something opened, once it's been drawn moving
		if (slide != null) {
			Object of = slide.equals("opening") ? mc.gui.screen() : EmotesPlus.picker;
			float at = ease(of, slide);
			if (at != (slide.equals("opening") || slide.equals("highlight") ? 1 : 0) || System.currentTimeMillis() - start > 250) {
				sliding(mc, slide, of);
				slide = null;
			}
		}
		switch (step) {
			case 0 -> {
				if (mc.gui.screen() instanceof TitleScreen && mc.gui.overlay() == null) {
					words();
					mc.createWorldOpenFlows().createFreshLevel("emotetest",
							new LevelSettings("emotetest", GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
							WorldOptions.testWorldWithRandomSeed(), WorldPresets::createTestWorldDimensions, new TitleScreen());
					next();
				}
			}
			case 1 -> {
				if (mc.player == null || mc.gui.screen() != null || System.currentTimeMillis() - start < 4000) {
					return;
				}
				send(mc, "hi o/ gl :star:", "hi ( ﾟ◡ﾟ)/ gl ✮");
				send(mc, "/msg Bob <3 ty", "/msg Bob ❤ ty");
				Config.replace = false;
				send(mc, "o/", "o/");
				Config.replace = true;
				mc.gui.setScreen(new ChatScreen("", false));
				type(mc, "nice :s");
				slide = "popupShown";
				next();
			}
			case 2 -> {
				if (System.currentTimeMillis() - start < 500) {
					return;
				}
				check("list is up", slide == null && ease(EmotesPlus.picker, "popupShown") == 1);
				shot(mc, "1-typing");
				slide = "shown";
				key(mc, InputConstants.KEY_DOWN);
				key(mc, InputConstants.KEY_UP);
				key(mc, InputConstants.KEY_TAB);
				same("tab picks the first", input(mc).getValue(), "nice ✮");
				click(mc, mc.gui.screen().width - 5, mc.gui.screen().height - 5);
				check("smiley opens the picker", Picker.isOpen());
				check("chat box still has the cursor", input(mc).isFocused());
				// the wave, first row of faces
				float unit = Math.max(1, mc.getWindow().getGuiScale() / 2F) / mc.getWindow().getGuiScale();
				mouse(mc, mc.gui.screen().width - 2 - 90 * unit, mc.gui.screen().height - 14 - (332 - 160) * unit);
				next();
			}
			case 3 -> {
				if (System.currentTimeMillis() - start < 600) {
					return;
				}
				check("picker is up", slide == null);
				shot(mc, "2-picker");
				java.util.Set<String> codes = new java.util.HashSet<>();
				for (Object spot : spots(mc)) {
					var tip = spot.getClass().getDeclaredMethod("tip");
					tip.setAccessible(true);
					codes.add((String) tip.invoke(spot));
				}
				check("every emote is in the picker", Emotes.HYPIXEL.stream().allMatch(e -> e.code().equals(":s:") || codes.contains(e.code())));
				float unit = Math.max(1, mc.getWindow().getGuiScale() / 2F) / mc.getWindow().getGuiScale();
				click(mc, mc.gui.screen().width - 2 - 90 * unit, mc.gui.screen().height - 14 - (332 - 160) * unit);
				LOG.info("TEST after clicking a face: {}", input(mc).getValue());
				check("clicking puts it in the chat box", input(mc).getValue().length() > "nice ✮".length() && mc.gui.screen() instanceof ChatScreen);
				String draft = input(mc).getValue();
				// + Add
				click(mc, mc.gui.screen().width - 2 - 88 * unit, mc.gui.screen().height - 14 - (332 - 24) * unit);
				check("+ Add opens your emotes", mc.gui.screen() instanceof MyEmotesScreen);
				slide = "opening";
				type(mc, "flower");
				((EditBox) mc.gui.screen().children().get(1)).setValue("✿ §cbloom");
				next();
				sent.clear();
				sent.add(draft);
			}
			case 4 -> {
				if (System.currentTimeMillis() - start < 600) {
					return;
				}
				check("window is up", slide == null);
				shot(mc, "3-adding");
				String draft = sent.getFirst();
				press(mc, "Add");
				check("added", Config.mine.size() == 1 && Config.mine.getFirst().code().equals(":flower:") && Config.mine.getFirst().text().equals("✿ bloom"));
				press(mc, "Add");
				check("empty isn't added", Config.mine.size() == 1);
				Config.add("lenny", "( ͡° ͜ʖ ͡°)");
				Config.add("sob", "😭");
				Config.add("gg/", "gg ez no re, well played everyone it was a really good game today");
				mc.gui.setScreen(mc.gui.screen());
				next();
			}
			case 5 -> {
				if (System.currentTimeMillis() - start < 300) {
					return;
				}
				shot(mc, "4-your-emotes");
				press(mc, "Done");
				check("back in chat with your message", mc.gui.screen() instanceof ChatScreen && input(mc).getValue().equals(sent.getFirst()));
				next();
			}
			case 6 -> {
				if (System.currentTimeMillis() - start < 300) {
					return;
				}
				shot(mc, "5-yours-tab");
				// Hypixel tab
				float unit = Math.max(1, mc.getWindow().getGuiScale() / 2F) / mc.getWindow().getGuiScale();
				click(mc, mc.gui.screen().width - 2 - (612 - 150) * unit, mc.gui.screen().height - 14 - (332 - 24) * unit);
				slide = "highlight";
				next();
			}
			case 7 -> {
				if (System.currentTimeMillis() - start < 400) {
					return;
				}
				check("tab moved", slide == null);
				shot(mc, "5b-hypixel-tab");
				check("and gets there", ease(EmotesPlus.picker, "highlight") == 0 && ease(EmotesPlus.picker, "page") == 0 && ease(EmotesPlus.picker, "shown") == 1);
				moving(mc);
				next();
			}
			case 8 -> {
				if (System.currentTimeMillis() - start < 400) {
					return;
				}
				shot(mc, "8-moved");
				UiWindow panel = panel();
				String typed = input(mc).getValue();
				sent.clear();
				sent.add(typed);
				click(mc, panel.guiX(584), panel.guiY(24));
				check("gear opens settings", mc.gui.screen() instanceof SettingsScreen);
				next();
			}
			case 9 -> {
				if (System.currentTimeMillis() - start < 700) {
					return;
				}
				shot(mc, "9-settings");
				press(mc, "Suggestions: on");
				check("suggestions off", !Config.suggestions);
				press(mc, "Suggestions: off");
				press(mc, "Reset");
				check("reset puts it back", !Config.pickerMoved());
				var slider = (AbstractWidget) mc.gui.screen().children().stream()
						.filter(c -> c instanceof AbstractWidget a && a.getMessage().getString().startsWith("Picker size")).findFirst().orElseThrow();
				click(mc, slider.getX() + 1, slider.getY() + 5);
				check("slider to the smallest", slider.getMessage().getString().equals("Picker size: 100%") && Config.pickerSize == 1);
				click(mc, slider.getX() + slider.getWidth() - 1, slider.getY() + 5);
				LOG.info("TEST biggest is {}", slider.getMessage().getString());
				check("and the biggest", Config.pickerSize > 1);
				press(mc, "Open");
				mc.gui.screen().onClose();
				check("your emotes goes back to settings", mc.gui.screen() instanceof SettingsScreen);
				press(mc, "Done");
				check("done goes back to chat with your message", mc.gui.screen() instanceof ChatScreen && input(mc).getValue().equals(sent.getFirst()));
				float size = Config.pickerSize;
				Config.pickerSize = 1;
				Config.load();
				check("sizes are saved", Config.pickerSize == size);
				next();
			}
			case 10 -> {
				if (System.currentTimeMillis() - start < 500) {
					return;
				}
				shot(mc, "10-biggest");
				UiWindow panel = panel();
				check("biggest still fits", panel.x >= 0 && panel.y >= 0);
				Config.resetPicker();
				Config.save();
				Screen parent = new TitleScreen();
				Screen settings = FabricLoader.getInstance().getEntrypointContainers("modmenu", ModMenuApi.class).stream()
						.filter(e -> e.getProvider().getMetadata().getId().equals("emotes-plus")).findFirst().orElseThrow()
						.getEntrypoint().getModConfigScreenFactory().create(parent);
				check("mod menu opens settings", settings instanceof SettingsScreen);
				mc.gui.setScreen(new ChatScreen("", false));
				Picker.open(false);
				next();
			}
			case 11 -> {
				if (System.currentTimeMillis() - start < 300) {
					return;
				}
				key(mc, InputConstants.KEY_ESCAPE);
				check("esc closes the picker first", !Picker.isOpen() && mc.gui.screen() instanceof ChatScreen);
				Picker.open(true);
				send(mc, "for you :flower: gg/", "for you ✿ bloom gg ez no re, well played everyone it was a really good game today");
				send(mc, "/myemotes add star ★★", "/myemotes add star ★★");
				send(mc, ":star:", "★★");
				Config.load();
				check("still there after a restart", Config.mine.size() == 5);
				send(mc, "/myemotes remove star", "/myemotes remove star");
				send(mc, ":star:", "✮");
				mc.gui.setScreen(null);
				next();
			}
			case 12 -> {
				if (System.currentTimeMillis() - start < 500) {
					return;
				}
				shot(mc, "6-chat");
				check("server never saw /myemotes", !unknown);
				check("picker closes with the chat", !Picker.isOpen());
				mc.options.guiScale().set(4);
				mc.resizeGui();
				Picker.open(false);
				mc.gui.setScreen(new ChatScreen("", false));
				next();
			}
			case 13 -> {
				if (System.currentTimeMillis() - start < 300) {
					return;
				}
				shot(mc, "7-picker-scale-4");
				key(mc, InputConstants.KEY_ESCAPE);
				mc.options.guiScale().set(2);
				mc.resizeGui();
				LOG.info("TEST DONE");
				next();
			}
			case 14 -> {
				step = 99;
				mc.stop();
			}
			default -> {
			}
		}
	}

	private static UiWindow panel() throws Exception {
		var field = Picker.class.getDeclaredField("panel");
		field.setAccessible(true);
		return (UiWindow) field.get(EmotesPlus.picker);
	}

	private static MouseButtonEvent at(double x, double y, int button) {
		return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
	}

	private static void drag(Screen screen, double x, double y, double dx, double dy) {
		ScreenMouseEvents.allowMouseClick(screen).invoker().allowMouseClick(screen, at(x, y, 0));
		ScreenMouseEvents.allowMouseDrag(screen).invoker().allowMouseDrag(screen, at(x + dx, y + dy, 0), dx, dy);
		ScreenMouseEvents.allowMouseRelease(screen).invoker().allowMouseRelease(screen, at(x + dx, y + dy, 0));
	}

	private static void moving(Minecraft mc) throws Exception {
		Screen screen = mc.gui.screen();
		UiWindow panel = panel();
		float x = panel.x;
		float y = panel.y;
		drag(screen, x + 20, y + 5, -200, -80);
		check("drag moves it", Math.abs(panel.x - (x - 200)) < 1 && Math.abs(panel.y - (y - 80)) < 1);
		drag(screen, panel.x + 20, panel.y + 5, -5000, 5000);
		check("can't go off screen", panel.x == 0 && panel.y + 326 * panel.perUnit() < input(mc).getY());
		drag(screen, panel.guiX(300), panel.guiY(200), 50, 0);
		check("only by the top bar", panel.x == 0);
		float scale = panel.scale;
		var scroll = ScreenMouseEvents.allowMouseScroll(screen).invoker();
		for (int i = 0; i < 9; i++) {
			scroll.allowMouseScroll(screen, panel.x + 20, panel.y + 5, 0, 0.1);
		}
		check("small scroll does nothing", panel.scale == scale);
		scroll.allowMouseScroll(screen, panel.x + 20, panel.y + 5, 0, 0.1);
		check("a notch is one size", panel.scale == scale + 0.25F);
		ScreenMouseEvents.allowMouseClick(screen).invoker().allowMouseClick(screen, at(panel.x + 20, panel.y + 5, 1));
		check("right click puts it back", panel.x == x && panel.y == y && panel.scale == scale && !Config.pickerMoved());
		drag(screen, x + 20, y + 5, -300, -60);
		scroll.allowMouseScroll(screen, panel.x + 20, panel.y + 5, 0, 1);
		scroll.allowMouseScroll(screen, panel.x + 20, panel.y + 5, 0, 1);
		mouse(mc, panel.x + 20, panel.y + 5);
	}

	private static List<?> spots(Minecraft mc) throws Exception {
		var field = Picker.class.getDeclaredField("spots");
		field.setAccessible(true);
		return (List<?>) field.get(EmotesPlus.picker);
	}

	private static void words() {
		Config.mine.clear();
		Config.replace = true;
		Emotes.rebuild();
		check("34 codes", Emotes.HYPIXEL.size() == 34);
		boolean once = true;
		for (Emotes.Emote emote : Emotes.HYPIXEL) {
			if (!Emotes.chat(emote.code()).equals(emote.plain()) || !Emotes.chat(emote.plain()).equals(emote.plain())) {
				check(emote.code(), false);
				once = false;
			}
		}
		check("every code swaps, and never twice", once);
		same("not inside words", Emotes.chat("to/from c/o/d w/h/ <30 10:30:45 http://a.b/c"), "to/from c/o/d w/h/ <30 10:30:45 http://a.b/c");
		same("stuck together", Emotes.chat("ily<3 :star::star: O/ o/!"), "ily❤ ✮✮ O/ ( ﾟ◡ﾟ)/!");
		same("capitals", Emotes.chat(":SHRUG:"), "¯\\_(ツ)_/¯");
		same("guild chat", Emotes.command("gc :s:"), "gc ☠");
		same("party chat", Emotes.command("party chat o/"), "party chat ( ﾟ◡ﾟ)/");
		same("names left alone", Emotes.command("msg :s: hi"), "msg :s: hi");
		same("other commands left alone", Emotes.command("ah o/ :star:"), "ah o/ :star:");
		same("too long stays as typed", Emotes.chat("o/ " + "a".repeat(250)), "o/ " + "a".repeat(250));
	}

}
