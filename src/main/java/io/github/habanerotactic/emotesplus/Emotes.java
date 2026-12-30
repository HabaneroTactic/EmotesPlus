package io.github.habanerotactic.emotesplus;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// every emote, and swapping codes for them
public final class Emotes {

	// text has colour codes, only used when drawing it here
	public record Emote(String code, String text) {
		public String plain() {
			return text.replaceAll("§.", "");
		}
	}

	// minecraft won't send anything longer
	public static final int LIMIT = 256;

	public static final List<Emote> HYPIXEL = load();

	private static final Pattern CHAT_COMMAND = Pattern.compile(
			"(?:(?:w|m|msg|tell|whisper|message)\\s+\\S+|r|reply|pc|pchat|gc|gchat|oc|ochat|cc|coopchat|ac|achat|shout"
					+ "|(?:p|party|g|guild)\\s+(?:chat|c))\\s+", Pattern.CASE_INSENSITIVE);

	private static Pattern pattern;
	private static final Map<String, String> SWAPS = new HashMap<>();

	private Emotes() {
	}

	private static List<Emote> load() {
		List<Emote> list = new ArrayList<>();
		try (BufferedReader in = new BufferedReader(new InputStreamReader(
				Emotes.class.getResourceAsStream("/assets/emotes-plus/emotes.tsv"), StandardCharsets.UTF_8))) {
			for (String line; (line = in.readLine()) != null; ) {
				String[] parts = line.split("\t");
				list.add(new Emote(parts[0], parts[1]));
			}
		} catch (IOException e) {
			throw new IllegalStateException("couldn't read the emote list", e);
		}
		return List.copyOf(list);
	}

	// yours first, so you can replace one of hypixel's
	public static List<Emote> all() {
		List<Emote> all = new ArrayList<>(Config.mine);
		for (Emote emote : HYPIXEL) {
			if (Config.mine.stream().noneMatch(mine -> mine.code.equalsIgnoreCase(emote.code))) {
				all.add(emote);
			}
		}
		return all;
	}

	// call after the list changes
	public static void rebuild() {
		SWAPS.clear();
		List<String> parts = new ArrayList<>();
		List<Emote> longestFirst = new ArrayList<>(all());
		longestFirst.sort((a, b) -> b.code.length() - a.code.length());
		for (Emote emote : longestFirst) {
			SWAPS.put(emote.code.toLowerCase(Locale.ROOT), emote.plain());
			String code = Pattern.quote(emote.code);
			if (emote.code.equals("<3")) {
				// ily<3 is fine, <30 isn't
				parts.add(code + "(?!\\d)");
			} else if (wrapped(emote.code)) {
				parts.add("(?i:" + code + ")");
			} else {
				// things like o/ only on their own, not inside to/from
				parts.add("(?<!\\S)" + code + "(?![\\p{L}\\p{N}/])");
			}
		}
		pattern = Pattern.compile(String.join("|", parts));
	}

	private static boolean wrapped(String code) {
		return code.length() > 2 && code.startsWith(":") && code.endsWith(":");
	}

	public static String chat(String message) {
		if (pattern == null) {
			rebuild();
		}
		String swapped = pattern.matcher(message).replaceAll(
				found -> Matcher.quoteReplacement(SWAPS.get(found.group().toLowerCase(Locale.ROOT))));
		return swapped.length() > LIMIT ? message : swapped;
	}

	// only the message part of /gc, /msg and so on
	public static String command(String command) {
		Matcher start = CHAT_COMMAND.matcher(command);
		if (!start.lookingAt()) {
			return command;
		}
		String swapped = command.substring(0, start.end()) + chat(command.substring(start.end()));
		return swapped.length() > LIMIT ? command : swapped;
	}

	// just a word turns into :word:, otherwise it'd change normal messages
	public static String tidyCode(String code) {
		code = code.strip().replaceAll("[\\s§]", "");
		return code.matches("[\\p{L}\\p{N}_-]+") ? ":" + code.toLowerCase(Locale.ROOT) + ":" : code;
	}

	public static String tidyText(String text) {
		return text.replaceAll("§.?", "").strip();
	}

	// what starts with it, then what contains it
	public static List<Emote> search(String typed, int most) {
		String part = typed.toLowerCase(Locale.ROOT);
		List<Emote> found = new ArrayList<>();
		for (Emote emote : all()) {
			if (emote.code.toLowerCase(Locale.ROOT).startsWith(part)) {
				found.add(emote);
			}
		}
		for (Emote emote : all()) {
			if (!found.contains(emote) && emote.code.startsWith(":") && emote.code.toLowerCase(Locale.ROOT).contains(part.substring(1))) {
				found.add(emote);
			}
		}
		return found.subList(0, Math.min(most, found.size()));
	}

}
