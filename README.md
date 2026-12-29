# Odd Spiders

**Alpha.** New looks for Minecraft's spiders, based on real species, plus other bugs that turn up in a spider's
place. Only the looks change: they move, bite and die like the game's own spider. They work for Java and Bedrock
players on the same server.

| | |
|---|---|
| ![Wolf Spider](cards/wolf-spider.png) | ![Praying Mantis](cards/praying-mantis.png) |

## Who's who

- **Wolf spider.** Grey-brown with a pale stripe, and eight eyes in rows.
- **Praying mantis.** Stands up tall with its front legs folded. It's tall enough that hits on its head and chest
  count too.

More spiders and bugs are planned.

## Installing

Made for Paper 26.3 and Geyser 2.12.2. Download these from the
[releases page](https://github.com/nufegiyq/odd-spiders/releases) and put them in your server folder:

| File | Goes in |
|---|---|
| `OddSpiders.jar` | `plugins/` |
| `OddSpidersBedrock.jar` | `plugins/Geyser-Spigot/extensions/` |
| `oddspiders.mcpack` | `plugins/Geyser-Spigot/packs/` |

Restart the server. Java players are offered the look when they join, straight from the release. Anyone who says
no sees ordinary spiders. If you don't have Bedrock players, you only need `OddSpiders.jar`.

You don't need to download `oddspiders-java.zip`. That's the file Java players get by themselves.

**One side effect:** for Java players who accept the look, ordinary spiders and cave spiders lose the glow in their
eyes. The game draws that glow even on an invisible spider, and it would float inside the new bodies.

## Letting them spawn by themselves

This is off until you type `/spiders natural on`. Then some of the spiders the game spawns take a new look:

- **Praying mantis:** only on open grass in plains, sunflower plains and meadows. Never in caves or under trees.
- **Wolf spider:** plains, meadows, snowy places, swamps, beaches and rivers, and now and then elsewhere above
  ground.

All other spiders stay ordinary, and the number of spiders doesn't change. If you remove the plugin, the ones already in
your world turn back into ordinary spiders.

## Commands

For operators:

| Command | What it does |
|---|---|
| `/spiders come wolf`, `/spiders come mantis` | Brings one |
| `/spiders crowd 10` | Brings that many, up to 30. You can add `wolf` or `mantis` |
| `/spiders show` | Brings one of each, standing still |
| `/spiders stay`, `/spiders walk` | Makes the ones you brought stand still, or lets them go |
| `/spiders remove` | Removes the ones you brought |
| `/spiders natural on`, `/spiders natural off` | Lets them spawn by themselves, or stops new ones |
| `/spiders pack` | Reads the settings again and checks the Java download address |

They ignore players in creative, and in daylight until you hit them, like any spider.

## What's been tested, and what hasn't

This is version 0.2.0, an alpha. Try it on a test server first, and keep backups.

- **Tested with pretend players:** bites and health match the ordinary spider, walking and climbing walls, where
  each one spawns, restarts, and that nothing is left behind when they die. Thirty attacking at once fit
  comfortably in the server's time.
- **Not tested by a real player yet,** on Java or Bedrock. How they look and move has only been checked in drawings
  made from the same numbers the game gets.
- **Not tested:** natural caves and hills (the test world is flat), and a mantis with a skeleton riding it.

Something odd? Please open an issue.

## Building them yourself

Needs Python 3 with Pillow, Java 25, and a Paper server that has been started once with Geyser installed.

    bash build.sh /path/to/your/paper-server

| Folder or file | What it is |
|---|---|
| `plug/` | The Paper plugin: the walking, the climbing, and where each one spawns |
| `ext/` | A small Geyser extension, so Bedrock players see their own bodies |
| `models/` | The two bodies: every box, and the paint |
| `export.py`, `bedrock.py`, `shapes.py` | Turn the models into the Java and Bedrock packs |

If you change how they look, your `oddspiders-java.zip` will be different, so host your own and set `java-pack-url`
in `plugins/OddSpiders/config.yml`.

## Lookalikes

If you think one of them looks like someone's work, please open an issue here. I'll credit the artist and
reach out to ask their permission.

## Credits

Designed by nufegiyq, built with Claude Code.

## License

Free to use, change and share under the [MIT License](LICENSE), artwork included. Not affiliated with Mojang,
Microsoft, PaperMC or GeyserMC, whose work they run on.
