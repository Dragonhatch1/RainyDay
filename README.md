# RainyDay

A weather mod for **GregTech: New Horizons** (Minecraft 1.7.10).

RainyDay replaces vanilla's on/off weather with a chain of **weather profiles** that flow into each other,
from clear skies to thunderstorms, each with its own rain strength, thunder, length and sounds.

## Weather profiles

| Profile | What it's like |
|---|---|
| **Clear** | No rain. |
| **Drizzle** | Light, quiet rain. |
| **Steady** | Normal rain with the odd distant rumble. |
| **Heavy** | Heavy rain, dark skies and distant thunder, but no lightning. |
| **Storm** | A full thunderstorm with lightning. |
| **Hail** | A rare storm that can develop from Storm. Hailstones fall and hurt anything caught outside. |
| **Thundering** | Can develop from Clear: thunder rumbling in the distance, but no rain. |

The weather moves along the chain **Clear → Drizzle → Steady → Heavy → Storm → Clear**. When a profile ends,
it can step back, stay or move forward. Strength and length are rolled fresh each time, so no two spells of
weather are quite the same.

Turn on **Perma Rain** in the config and it never stops raining: Clear and Thundering are skipped.

## Hail

- Hailstones fall all around you like rain and bounce off the ground. You can watch them through a window.
- Players and mobs without a **helmet**, and horses without **horse armor**, take damage when caught
  outside. Helmets wear down instead, so a long hailstorm can break one.
- Any roof or tree overhead keeps you safe. Hail can kill, so bring your animals inside.

## Sounds

- Each profile has its own **rain sound**, from a light patter in Drizzle to a downpour in Storm.
- **Distant thunder** rumbles every so often in Steady, Heavy, Storm, Hail and Thundering, quieter indoors.
- RainyDay comes with its own **thunder sounds**, used for lightning too.
- Thunder **fades the deeper you go underground**, so storms are quiet in a deep mine.

## Weather TV

A block that shows the weather. Right-click it for a **forecast** in chat:

```
[Weather TV] Now: Heavy for another 12m 30s
[Weather TV] Next: Storm, lasting 9m 10s
```

- The screen plays an **animation for the current weather** (sunny clouds, rain, lightning, hail) and flickers
  to static when the weather changes.
- It gives off a dim glow.
- Crafted from iron, a glass pane and redstone. With **GregTech 5 Unofficial** installed it uses a GregTech
  recipe instead: screws, an LV circuit, vacuum tubes and an LV Machine Casing.

### Flat TV

A thin TV that hangs on a wall and **grows as you add blocks**. One block is a dark screen. Put them together and
they turn into one big TV, with a weather presenter pointing at the **current weather**. Every 15
seconds it swaps to an **UP NEXT** screen for 15 seconds, with the same presenter:

| Blocks (tall x wide) | TV |
| --- | --- |
| 2x2 | Presenter up close |
| 2x3 | News desk |
| 3x3 | Full studio |

- Comes in **black** and **silver**. Only blocks of the same colour, on the same wall, join up.
- A weatherman or a weatherwoman presents, picked at random each time the weather changes.
- Break a block and the rest turn back into the biggest TV that still fits.
- To add to a TV, click its edge with another one in your hand.
- Costs the same as a Weather TV: put a Weather TV in a crafting grid by itself to get a black one, again for
  silver, and again to turn it back.

## Weather icon

A small icon on your screen shows the current weather. Press **H** to drag it anywhere and resize it.

## Extras

- **LabPBR support:** the Weather TV, Flat TVs and hailstones include LabPBR normal and specular maps. With a shaderpack
  that supports them, the TV gets metal reflections and depth, and its screen glows with the picture on it.
  Without shaders they're simply ignored.
- **Fast travel:** the rain sound keeps up with you, so you can't outrun it on a horse.

## Installing

Put the jar in the `mods/` folder of the server and every player (or just your own for singleplayer).
Settings are in `config/rainyday.cfg`.

**Dynamic Surroundings users:** turn off its weather effects (`Disable Weather Effects = true`), since they
fight RainyDay over the rain.

## Building

Uses the GTNH ExampleMod template. Building needs Java 25; the mod itself runs on Java 8.

```
./gradlew build
```

The jar ends up in `build/libs/`.
