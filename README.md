# Emotes++

Hypixel's MVP++ chat emotes without needing MVP++, plus any you want to add yourself. Type `o/` or `:star:` like normal and it turns into the emote when you press enter.

![The emote picker](docs/picker.png)

I made it because I'm broke and couldn't find a mod that does this on newer versions.

This mod is unofficial and isn't affiliated with or endorsed by Hypixel. Their allowed mods page doesn't mention emote mods either way, so use it at your own risk.

## Download

Get the jar from [Releases](https://github.com/HabaneroTactic/EmotesPlus/releases/latest) and put it in your mods folder. It's for Minecraft 26.2 and needs [Fabric](https://fabricmc.net/use/) and [Fabric API](https://modrinth.com/mod/fabric-api). Mod Menu is optional.

## How to use

- Type a code in chat, like `<3`, `:shrug:` or `o/`. It also works in `/msg`, `/r`, `/pc`, `/gc` and the other chat commands.
- Click the smiley at the end of the chat bar to pick one from a list.
- Type `:` and a letter or two to get suggestions. Tab picks one, and the arrow keys move up and down.
- Add your own with **+ Add** in the picker, or `/myemotes add <code> <emote>`. `/myemotes` shows the ones you have.
- Drag the picker by its top bar to move it, and scroll on the bar to resize it. Right click puts it back.
- Settings are behind the gear in the picker, in Mod Menu, or `/myemotes settings`. You can turn the swapping off there if you only want to use the picker.

## Good to know

- Other people see the emotes without the colours, since those only come with MVP++.
- They don't need the mod to see them. It's just normal text.
- Hypixel might block some symbols depending on your rank.

## Building

If you'd rather build it yourself, you need JDK 25.

```bash
./gradlew build
```

The jar ends up in `build/libs/`.

## License

All rights reserved. The code is public so you can see what it does, and you're welcome to build it yourself, but please don't re-upload it or release your own version without asking. Details in [LICENSE](LICENSE), and the fonts' licenses are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
