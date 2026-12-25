# FabricRust

<img src="src/loader/resources/assets/fabricrust/icon.png" width="128" align="right" alt="FabricRust logo">

**The same game in less memory.**

FabricRust is a Java and Rust mod for Fabric that lowers how much memory Minecraft needs. It works on clients and on servers. Everything is on from the first start, and every optimization has its own switch.

## Memory & Performance

FabricRust keeps rarely used data out of the Java heap, skips data the game does not need yet, and lets go of what it no longer needs.

This is the same game without and with FabricRust. No other mod was installed, and Java could use up to 3 GB:

| Minecraft | Scene | Whole game | Java heap |
| --- | --- | --- | --- |
| 1.18.2 | Title screen | 2,021 → 511 MB (−75%) | 334 → 141 MB (−58%) |
| 1.19.2 | Title screen | 2,168 → 530 MB (−76%) | 356 → 147 MB (−59%) |
| 1.20.1 | World, render distance 12 | 2,415 → 1,273 MB (−47%) | 577 → 377 MB (−35%) |
| 1.21.1 | World, render distance 12 | 1,628 → 1,198 MB (−26%) | 470 → 377 MB (−20%) |
| 26.1.2 | World, render distance 12 | 3,490 → 2,852 MB (−18%) | 591 → 474 MB (−20%) |

*Whole game* is what the system counts after five quiet minutes, or twelve on Minecraft 26.1.2. *Java heap* is what remains there after a full garbage collection. The numbers are means of 3 to 12 games each, on Linux, with version 1.1. Minecraft versions that are not in the table were not measured.

Since Minecraft 26.1 the launcher uses a garbage collector (ZGC) that holds on to its memory for longer, so the whole game shrinks less there.

Creating a world took as long as before. Opening one did too on Minecraft 1.20.1, and took 0.3 seconds longer on 26.1.2 (3.1 instead of 2.8). What you gain depends on your mods, hardware, JVM flags and world.

## Tested in Modpacks

Each pack was played without and with FabricRust on the same computer (Windows 11, 4 cores, 20 GB of RAM). A script did the same in every game: it created a new world with the same seed, waited, moved 1,920 blocks away in six jumps, and waited again.

| Modpack | Limit for Java | Needed by Java | Objects in memory | Whole game |
| --- | --- | --- | --- | --- |
| Create Astral (1.18.2, 202 mods) | 6 GB | 2,607 → 1,564 MB (−40%) | 68.0 → 34.3 million (−50%) | 7,714 → 5,240 MB (−32%) |
| Prominence II (1.20.1, 463 mods) | 6 GB | 2,889 → 2,326 MB (−19%) | 65.1 → 50.3 million (−23%) | 10,960 → 10,137 MB (−8%) |
| Prominence II (1.20.1, 463 mods) | 4 GB | 2,780 → 2,750 MB (−1%) | 63.2 → 60.3 million (−5%) | 8,772 → 8,070 MB (−8%) |

*Needed by Java* is what a full garbage collection left at the end. *Whole game* is the memory that Windows had set aside for the game just before. The games with 6 GB were played with version 1.1, and the ones with 4 GB with 1.0. Each line compares two single games, so a small difference proves nothing.

What stood out:

* **Create Astral needs 1 GB less.** With 6 GB, Java needed 2.6 GB without the mod and 1.6 GB with it. The whole game took 5.2 GB, and 7.0 GB in another game while the computer was less busy, instead of 7.7 GB.
* **Where the difference comes from in Create Astral.** WorldEdit kept a table of neighbours for each of 300,000 block states, 570 MB. CIT Resewn gave every item eight objects that only a drawn item needs, 175 MB. Another 75 MB was the model loader, and 50 MB recipes that KubeJS kept.
* **Prominence II needs about 0.5 GB less.** With 6 GB, Java needed 2.8 to 3.0 GB in three games without the mod, 2.6 to 2.8 GB in three games with version 1.0, and 2.3 GB with 1.1. The whole game took 0.5 to 0.8 GB less. With a limit of 4 GB the heap ran full without the mod and with version 1.0, so give this pack more.
* **Where the difference comes from in Prominence II.** 130 MB are item stacks: they went from 1.7 to 0.6 million, because FabricRust forgets the ones that recipes make when nobody asks for them. Another 130 MB are the NBT of structures and items, 85 MB lists that Resourceful Lib fills and never uses again, and 60 MB names that the game kept several times.
* **The numbers move.** Just Enough Structures, a mod in Prominence II, studies thousands of structures after you join, and what it has loaded at the end is different every time. While it works, the garbage collector stops the game for up to 3 seconds at a time, with and without FabricRust.
* **Loading, FPS and ticks** are not compared, because the computer was also used for other things during some of the games.

## What It Optimizes

### Lower RAM Usage

* Frees what the model loader of the game holds after loading, because mods such as Balm and Porting Lib, a part of Create, keep it. In Create Astral that is 75 MB (up to Minecraft 1.20.1).
* Packs structure templates, which mods bring by the thousand, instead of keeping two objects per block. Templates that nothing used for five minutes are forgotten.
* Builds the converter for old worlds, one of the largest things in memory, only when old data shows up.
* Keeps translations compressed in Rust memory. Only the texts in use are in the Java heap.
* Forgets the noise of a chunk once its terrain is finished, like Minecraft 26.3 does.
* Forgets the items that recipes take from tags when nothing asked for them in two minutes (Minecraft 1.20.1 and 1.21.1). The game makes them again when somebody does.
* Forgets the parsed source of a shader pack a minute after Iris built it. A large pack leaves more than a million objects.
* Reserves memory for building chunks when it is needed, not 27 MB per thread in advance (up to Minecraft 1.20.1).
* Stores the light of a section as a single number when every block in it has the same level.
* Drops the debug lock that vanilla keeps in every block and biome container, and decoded sounds when you leave a world.
* Keeps NBT, the data of items, chests and structures, without the empty space around it, in less than half the memory.
* Keeps once what the game repeats: the parts that are the same in every empty chunk section, and the name of a mod in each of its identifiers.
* Finds the model of a block state by its name instead of keeping a list of all names (up to Minecraft 1.21.4).
* Lets go of lists that Resourceful Lib, Continuity and KubeJS fill and then never use again.
* Keeps once what WorldEdit before 7.4 knows about block states, instead of one table for each state. In Create Astral that is 570 MB.
* Makes the eight objects that CIT Resewn adds to every item when the item is drawn, not for each of a million items. In Create Astral that is 175 MB.
* Lets the G1 garbage collector, the default before Minecraft 26.1, return unused heap to your system once the game has loaded. On Linux, the memory that the game freed outside the heap goes back too, 44 to 165 MB in the tests. ZGC, the default since, gets a soft limit of twice what the game needs, so it no longer fills up to yours. Your own JVM flags always win.

### Faster Loading & World Generation

* Decompresses saved chunks with Rust in less than half the time Java needs, and compresses them in 30% less time. The files stay in the vanilla format, so you can remove the mod at any time.
* Starts the game without preparing the converter for old worlds first. On Minecraft 1.18.2 and 1.19.2 the game finished loading about 3 seconds sooner in the test. An old world still gets converted, and the converter is prepared then.
* Leaves world generation alone: same seeds, same terrain.

### Smoother FPS & Server Ticks

* Takes no debug lock on every block change.
* Leaves the garbage collector less to scan. In the 1.20.1 world of the first table it was 7.0 instead of 9.6 million objects.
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

1. Install [Fabric Loader](https://fabricmc.net/use/) for your Minecraft version.
2. Download the FabricRust build for the same version: 1.18.2, 1.19.2, 1.20.1, 1.21.1, 1.21.4, 26.1.2, 26.3 or 26.4.1.
3. Put the JAR in your `mods` folder and start the game.

FabricRust works on clients and dedicated servers, and only one side needs it. It does not need Fabric API.

**Which Fabric Loader:** 0.16 or newer. Minecraft 26.1.2 needs 0.18.4, 26.3 needs 0.19.3 and 26.4.1 needs 0.20. The first version, 1.0, needs 0.19.5 on Minecraft 1.19.2 and newer: with an older one it closes the game.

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
