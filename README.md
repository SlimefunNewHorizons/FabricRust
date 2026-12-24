# FabricRust

<img src="src/loader/resources/assets/fabricrust/icon.png" width="128" align="right" alt="FabricRust logo">

**The same game in less memory.**

FabricRust is a Java and Rust mod for Fabric that lowers how much memory Minecraft needs. It works on clients and on servers. Everything is on from the first start, and every optimization has its own switch.

## Memory & Performance

FabricRust keeps rarely used data out of the Java heap, skips data the game does not need yet, and lets go of what it no longer needs.

This is the same game without and with FabricRust. No other mod was installed, and Java could use up to 3 GB:

| Minecraft | Scene | Whole game | Java heap |
| --- | --- | --- | --- |
| 1.18.2 | Title screen | 1,991 → 730 MB (−63%) | 334 → 186 MB (−44%) |
| 1.19.2 | Title screen | 2,174 → 794 MB (−63%) | 356 → 193 MB (−46%) |
| 1.20.1 | World, render distance 12 | 2,330 → 2,022 MB (−13%) | 577 → 537 MB (−7%) |
| 1.21.1 | World, render distance 12 | 1,601 → 1,410 MB (−12%) | 467 → 420 MB (−10%) |
| 26.1.2 | World, render distance 12 | 3,454 → 3,475 MB (+1%) | 565 → 504 MB (−11%) |

*Whole game* is what the system counts after five quiet minutes. *Java heap* is what remains there after a full garbage collection. The numbers are means of a few games on Linux, some of a single one, with development builds of version 1.0. Minecraft versions that are not in the table were not measured.

Since Minecraft 26.1 the launcher uses a garbage collector (ZGC) that holds on to its memory, so there only the heap has more room.

Creating or opening a world took about as long as before. What you gain depends on your mods, hardware, JVM flags and world.

## Tested in Modpacks

**There is no finished comparison on Fabric yet.** The test pack is Prominence II (1.20.1, 463 mods), and so far it was only played without FabricRust. That game shows what there is to save:

* Java needed 2,973 MB for 67.3 million objects, and the whole game took 10,954 MB.
* 1.25 of the 1.64 million item stacks belonged to recipes. FabricRust forgets those that nothing asked for in two minutes.
* About 1 GB was reserved for building chunks. FabricRust reserves that memory when it is needed.

PureForgeRust, the Forge version of the same code, has been compared. What Java needed went 2,708 → 1,598 MB (−41%) in NightfallCraft (200 mods) and 4,096 → 3,779 MB (−8%) in Better MC (386 mods). Part of that comes from fixes that only Forge needs, so expect other numbers on Fabric. The details are in the [README of PureForgeRust](https://github.com/SlimefunNewHorizons/PureForgeRust#tested-in-modpacks).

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
* Leaves the garbage collector less to scan. In the 1.20.1 world of the first table it was 8.0 instead of 9.6 million objects.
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
