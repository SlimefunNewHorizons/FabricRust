# FabricRust

<img src="src/loader/resources/assets/fabricrust/icon.png" width="128" align="right" alt="FabricRust logo">

**The same game in less memory.**

FabricRust is a Java and Rust mod for Fabric that lowers how much memory Minecraft needs. It works on clients and on servers. Everything is on from the first start, and every optimization has its own switch.

## Memory & Performance

FabricRust keeps rarely used data out of the Java heap, skips data the game does not need yet, and lets go of what it no longer needs.

This is the same game without and with FabricRust. No other mod was installed, and Java could use up to 3 GB:

| Minecraft | Scene | Whole game | Java heap |
| --- | --- | --- | --- |
| 1.18.2 | Title screen | 2,011 → 527 MB (−74%) | 334 → 146 MB (−56%) |
| 1.19.2 | Title screen | 2,164 → 537 MB (−75%) | 356 → 153 MB (−57%) |
| 1.20.1 | World, render distance 12 | 2,460 → 1,333 MB (−46%) | 579 → 395 MB (−32%) |
| 1.21.1 | World, render distance 12 | 1,526 → 1,154 MB (−24%) | 466 → 372 MB (−20%) |
| 26.1.2 | World, render distance 12 | 3,431 → 3,336 MB (−3%) | 566 → 451 MB (−20%) |

*Whole game* is what the system counts after five quiet minutes. *Java heap* is what remains there after a full garbage collection. The numbers are means of two to eight games each, on Linux. Minecraft versions that are not in the table were not measured.

Since Minecraft 26.1 the launcher uses a garbage collector (ZGC) that holds on to its memory, so there only the heap has more room.

Creating a world took as long as before, and opening one took 0.2 seconds longer on average. What you gain depends on your mods, hardware, JVM flags and world.

## Tested in Modpacks

Each pack was played without and with FabricRust on the same computer (Windows 11, 4 cores, 20 GB of RAM). A script did the same in every game: it created a new world with the same seed, waited, moved 1,920 blocks away in six jumps, and waited again.

| Modpack | Limit for Java | Needed by Java | Objects in memory | Whole game |
| --- | --- | --- | --- | --- |
| Prominence II (1.20.1, 463 mods) | 6 GB | 2,889 → 2,803 MB (−3%) | 65.1 → 63.1 million (−3%) | 10,960 → 10,423 MB (−5%) |
| Prominence II (1.20.1, 463 mods) | 4 GB | 2,780 → 2,750 MB (−1%) | 63.2 → 60.3 million (−5%) | 8,772 → 8,070 MB (−8%) |

*Needed by Java* is what a full garbage collection left at the end. *Whole game* is the memory that Windows had set aside for the game just before. Each line compares two single games, so a small difference proves nothing.

What stood out:

* **Prominence II gains little.** FabricRust does not change most of what fills its memory, such as the recipe viewer, animated models, maps and block states. With a limit of 4 GB the heap ran full without and with FabricRust, so give this pack more.
* **Where the difference comes from.** Item stacks went from 1.7 to 0.5 million, because FabricRust forgets the ones that recipes make when nobody asks for them. Structure templates take 6 bytes per block instead of 52. Outside the heap the game took 0.5 to 0.7 GB less, mostly memory for drawing that used to be reserved in advance.
* **The numbers move.** Just Enough Structures, a mod in the pack, studies thousands of structures after you join, and what it has loaded at the end is different every time. In three games each with 6 GB, some of them with earlier builds, Java needed 2.6 to 2.8 GB with FabricRust and 2.8 to 3.0 GB without it.
* **The long pauses stay.** While that mod works, the garbage collector stops the game for up to 3 seconds at a time, with and without FabricRust.
* **Loading, FPS and ticks** are not compared, because the computer was also used for other things during some of the games.

## What It Optimizes

### Lower RAM Usage

* Packs structure templates, which mods bring by the thousand, instead of keeping two objects per block. Templates that nothing used for five minutes are forgotten.
* Builds the converter for old worlds, one of the largest things in memory, only when old data shows up.
* Keeps translations compressed in Rust memory. Only the texts in use are in the Java heap.
* Forgets the noise of a chunk once its terrain is finished, like Minecraft 26.3 does.
* Forgets the items that recipes take from tags when nothing asked for them in two minutes (Minecraft 1.20.1 and 1.21.1). The game makes them again when somebody does.
* Forgets the parsed source of a shader pack a minute after Iris built it. A large pack leaves more than a million objects.
* Reserves memory for building chunks when it is needed, not 27 MB per thread in advance (up to Minecraft 1.20.1).
* Stores the light of a section as a single number when every block in it has the same level.
* Drops the debug lock that vanilla keeps in every block and biome container, and decoded sounds when you leave a world.
* Lets the G1 garbage collector, the default before Minecraft 26.1, return unused heap to your system once the game has loaded. On Linux, the memory that the game freed outside the heap goes back too, 44 to 165 MB in the tests. Your own JVM flags always win.

### Faster Loading & World Generation

* Decompresses saved chunks with Rust in less than half the time Java needs, and compresses them in 30% less time. The files stay in the vanilla format, so you can remove the mod at any time.
* Unpacks saved chunks on worker threads instead of a single one (Minecraft 1.19.2 and newer).
* Starts the game without preparing the converter for old worlds first. On Minecraft 1.18.2 and 1.19.2 the game finished loading about 3 seconds sooner in the test. An old world still gets converted, and the converter is prepared then.
* Leaves world generation alone: same seeds, same terrain.

### Smoother FPS & Server Ticks

* Takes no debug lock on every block change.
* Leaves the garbage collector less to scan. In the 1.20.1 world of the first table it was 7.5 instead of 9.6 million objects.
* Does not touch rendering. For more FPS, add Sodium.

## Compatibility

FabricRust runs next to other performance mods such as Sodium, Lithium, FerriteCore and ModernFix.

* **Automatic stand-down:** when C2ME, Moonrise, ModernFix, LazyDFU or Starlight is installed, FabricRust switches off the optimizations that mod already covers. `/fabricrust status` tells you which.
* **Configurable:** turn single optimizations on or off in `config/fabricrust.properties`.

## Native Runtime & Platforms

You do not need to install Rust. Everything is inside the JAR:

* **Native Rust library:** Windows x64, Linux x64 and macOS (Apple Silicon and Intel).
* **Automatic Java fallback:** on any other system, or with `native=false` in the config, Minecraft's own Java code does the two jobs that need Rust. The other optimizations keep working.

**Security & Privacy:** FabricRust compares the library on disk with the one in the JAR before every load. It collects no data and never uses the network.

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.16 or newer for your Minecraft version.
2. Download the FabricRust build for the same version: 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.4, 26.1.2 or 26.3.
3. Put the JAR in your `mods` folder and start the game.

FabricRust works on clients and dedicated servers, and only one side needs it. It does not need Fabric API.

Back up your worlds before you install or update any mod, and report problems on [GitHub](https://github.com/SlimefunNewHorizons/FabricRust/issues).

## FAQ

**Will FabricRust increase my FPS?**
Its focus is memory and loading. If your game stutters because it runs out of memory, it can help. For a higher frame rate, use a rendering mod as well.

**Does it replace FerriteCore, ModernFix, Sodium or Lithium?**
No. It does other things, and you can use them together.

**How much RAM will I save?**
It depends on your mods and your world. The tables above show how far apart the results are. To see yours, play the same world with and without FabricRust and compare the memory in your task manager.

**Can I use it on a dedicated server?**
Yes. What only a client needs, such as the optimizations for translations and sounds, stays off there.

## Commands

* `/fabricrust status`: shows every optimization, and the reason when one is off.
* `/fabricrust memory`: shows how much memory Java and the Rust library use.
* `/fabricrust diagnostics`: shows both, plus the versions of your game, loader, Java and system. Add it to bug reports.

On a dedicated server, only operators can use them.

## License

FabricRust is free software under the [GNU General Public License v3.0](https://github.com/SlimefunNewHorizons/FabricRust/blob/main/LICENSE). You can use it, share it, change it and add it to modpacks. Versions you change and share must keep this license.

FabricRust is an independent project inspired by ForgeRust for NeoForge. It contains none of its code and is not affiliated with it.

## Links

* **Bug reports and issues:** [GitHub Issues](https://github.com/SlimefunNewHorizons/FabricRust/issues)
* **Support development:** [Ko-fi](https://ko-fi.com/chagui68)
