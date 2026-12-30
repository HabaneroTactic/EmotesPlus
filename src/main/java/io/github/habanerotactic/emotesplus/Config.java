package io.github.habanerotactic.emotesplus;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public final class Config {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	public static boolean replace = true;
	// the list that comes up when you type a colon
	public static boolean suggestions = true;
	// 1 = normal
	public static float pickerSize = 1;
	public static float listSize = 1;
	// 0-1 across the screen, -1 = above the smiley
	public static float pickerX = -1;
	public static float pickerY = -1;
	public static final List<Emotes.Emote> mine = new ArrayList<>();

	private static class Saved {
		boolean replace = true;
		boolean suggestions = true;
		float pickerSize = 1;
		float listSize = 1;
		float pickerX = -1;
		float pickerY = -1;
		List<Emotes.Emote> mine = new ArrayList<>();
	}

	private Config() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("emotes-plus.json");
	}

	public static void load() {
		mine.clear();
		if (Files.exists(file())) {
			try {
				Saved saved = GSON.fromJson(Files.readString(file()), Saved.class);
				if (saved != null) {
					replace = saved.replace;
					suggestions = saved.suggestions;
					pickerSize = size(saved.pickerSize);
					listSize = size(saved.listSize);
					pickerX = saved.pickerX;
					pickerY = saved.pickerY;
					for (Emotes.Emote emote : saved.mine == null ? List.<Emotes.Emote>of() : saved.mine) {
						if (emote != null && emote.code() != null && !emote.code().isBlank() && emote.text() != null) {
							mine.add(emote);
						}
					}
				}
			} catch (Exception e) {
				EmotesPlus.LOG.warn("couldn't read emotes-plus.json, keeping a copy of it", e);
				try {
					Files.copy(file(), file().resolveSibling("emotes-plus.json.broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
				}
			}
		}
		Emotes.rebuild();
	}

	private static float size(float size) {
		return size >= 0.25F && size <= 8 ? size : 1;
	}

	public static boolean pickerMoved() {
		return pickerX >= 0 && pickerY >= 0;
	}

	public static void resetPicker() {
		pickerSize = 1;
		pickerX = pickerY = -1;
	}

	public static void save() {
		Saved saved = new Saved();
		saved.replace = replace;
		saved.suggestions = suggestions;
		saved.pickerSize = pickerSize;
		saved.listSize = listSize;
		saved.pickerX = pickerX;
		saved.pickerY = pickerY;
		saved.mine = mine;
		try {
			Path temp = file().resolveSibling("emotes-plus.json.tmp");
			Files.writeString(temp, GSON.toJson(saved));
			Files.move(temp, file(), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			EmotesPlus.LOG.warn("couldn't save emotes-plus.json", e);
		}
	}

	// null if it worked, otherwise what's wrong
	public static String add(String code, String text) {
		code = Emotes.tidyCode(code);
		text = Emotes.tidyText(text);
		if (code.length() < 2) {
			return "Type a code first, like :flower:";
		}
		if (text.isEmpty()) {
			return "Type or paste the emote too";
		}
		if (code.startsWith("/")) {
			return "A code can't start with /";
		}
		remove(code);
		mine.add(new Emotes.Emote(code, text));
		Emotes.rebuild();
		save();
		return null;
	}

	public static boolean remove(String code) {
		String tidy = Emotes.tidyCode(code);
		boolean gone = mine.removeIf(emote -> emote.code().equalsIgnoreCase(tidy));
		if (gone) {
			Emotes.rebuild();
			save();
		}
		return gone;
	}

}
