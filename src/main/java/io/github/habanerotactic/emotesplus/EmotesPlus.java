package io.github.habanerotactic.emotesplus;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.habanerotactic.emotesplus.ui.Ui;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class EmotesPlus implements ClientModInitializer {

	public static final Logger LOG = LoggerFactory.getLogger("Emotes++");
	public static Picker picker;

	@Override
	public void onInitializeClient() {
		Config.load();
		ClientSendMessageEvents.MODIFY_CHAT.register(message -> Config.replace ? Emotes.chat(message) : message);
		ClientSendMessageEvents.MODIFY_COMMAND.register(command -> Config.replace ? Emotes.command(command) : command);
		ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
			if (screen instanceof ChatScreen chat) {
				Ui.forgetText();
				picker = new Picker(chat);
			}
		});
		// /emotes, /emoji and /emojis are hypixel's
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("myemotes")
				.executes(c -> {
					c.getSource().getClient().schedule(() -> c.getSource().getClient().gui.setScreen(new MyEmotesScreen(null, null)));
					return 1;
				})
				.then(literal("settings").executes(c -> {
					c.getSource().getClient().schedule(() -> c.getSource().getClient().gui.setScreen(new SettingsScreen(null, null)));
					return 1;
				}))
				.then(literal("add").then(argument("code and emote", StringArgumentType.greedyString()).executes(c -> {
					String[] parts = StringArgumentType.getString(c, "code and emote").strip().split("\\s+", 2);
					String problem = parts.length < 2 ? "It goes /myemotes add code emote" : Config.add(parts[0], parts[1]);
					say(c.getSource(), problem != null ? "§c" + problem
							: "§aAdded §f" + Emotes.tidyCode(parts[0]) + " §7→ §f" + Emotes.tidyText(parts[1]));
					return 1;
				})))
				.then(literal("remove").then(argument("code", StringArgumentType.greedyString())
						.suggests((c, builder) -> {
							Config.mine.forEach(emote -> builder.suggest(emote.code()));
							return builder.buildFuture();
						})
						.executes(c -> {
							String code = StringArgumentType.getString(c, "code");
							say(c.getSource(), Config.remove(code) ? "§aRemoved §f" + Emotes.tidyCode(code) : "§cYou don't have one called " + code);
							return 1;
						})))));
	}

	private static void say(FabricClientCommandSource source, String text) {
		source.sendFeedback(Component.literal(text));
	}

}
