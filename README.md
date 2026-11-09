<p align="center"><img src="src/main/resources/assets/system22/icon.png" width="128" alt="System22"></p>

<h1 align="center">System22</h1>
<p align="center">Hypixel SkyBlock QOL Mod</p>

## Requirements

- Minecraft 26.1.2
- Fabric Loader 0.18.4 or newer
- Fabric API 0.154.2 or newer

Sodium works with it but isn't needed.

Version 0.1.0 and newer are on Minecraft 26.3, in the [`26.3`](https://github.com/22yrs/System22/tree/26.3) branch.

## Install

1. Put the System22 jar in your `mods` folder.
2. Launch the game and open the settings with `/22`.

Each jar is made for one player, so don't share yours. Updates show up in `/22` under Update.

## Features

**Dungeons**
- Dungeon map with map info (score, secrets, deaths, crypts)
- Dungeon splits with personal bests, pace and terminal sections
- 270/300 score messages, secret display, room secrets timer, puzzle overlay and solver
- Floor 7 helpers: Simon Says progress and practice, terminal tracker, positional alerts, Storm death time, explosive shot tracker, 3x3 blocks

**Trackers**
- Run tracker (`/tracker`) with sessions, floors, players, loot and a kicklist
- Croesus loot tracker (`/loot`) and potion sales tracker

**Party**
- Party Finder join sound, join message and auto kick
- Party chat commands and custom death messages

**Chat and HUD**
- Chat peek, chat stacking, chat filters, hide boss dialogue
- Action bar customizer, clock, timer (`/timer`), pet swap title, compact tab list
- Hide XP bar, absorption hearts and mount health
- Screen image and screen text, Notch (song, lyrics, clock, FPS, TPS and ping at the top), cosmetic name changer
- Easier warps and calls, old master stars and gemstones

**Garden**
- Pest timer, mouse lock (`/mouselock`), composter tracker with a refill key

## Commands

| Command | What it does |
|---|---|
| `/22` | Opens the settings |
| `/22 hud` | Moves HUD elements |
| `/22 changelog` | Shows what's new |
| `/22 update` | Opens the Update page |
| `/tracker` | Opens the run tracker |
| `/splitspb <floor>` | Shows your split personal bests (for example `/splitspb m7` or `/splitspb e`) |
| `/loot` | Opens the Croesus loot tracker |
| `/timer set <time>` | Starts a HUD timer (`/timer show`, `/timer stop`) |
| `/mouselock` | Locks or unlocks your view |

## License

All rights reserved, see [LICENSE](LICENSE).

System22 includes JLayer (LGPL 2.1), javasound-aac (Apache 2.0) and TwelveMonkeys ImageIO (BSD 3-Clause). Their licenses are in [`src/main/resources/META-INF/licenses`](src/main/resources/META-INF/licenses) and inside the jar.

System22 is not affiliated with Hypixel or Mojang.
