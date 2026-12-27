# Changelog (26.1.2)

## 1.1.1+mc26.1.2

- The Config button in the mod list opens NeoForge's config screen. Server settings are changed there while you're in a world, and count for all your worlds.

## 1.1.0+mc26.1.2

Create support is back, for Create Reforged. It turns on by itself when Create is installed, and each part has a switch in the new `create` section of the server config.

- Create Mechanical Crafter grids work again: a Reliquary on any one crafter lays the contract's pattern out over the grid. JEI's + at the radio does the same for one craft, for patterns of any size.
- New: put a Reliquary on a Create mixer or press and it works the basin beneath.
- New: put a Reliquary right on a Create crushing wheel and it feeds the gap between the wheels.
- New: put a Reliquary on a Create Blaze Burner and Spirit heats it while the basin on top needs it, for what a lit furnace costs. Superheating still takes blaze cakes.
- New: contracts for Create's sequenced assembly (tracks, sturdy sheets, precision mechanisms). Give each press, spout and deployer station a Reliquary with the contract, and the radio brings the parts and carries the item between them.
- New: put a Create packager on the radio and packages are opened into storage.
- New: a Display Link on the radio shows storage, the running jobs or the Spirit left on a display board.
- Fixed: Create's machines and packagers joined the pool when they touched the tar, so the radio could put your wheat away in a millstone. They count as machines now and need a Reliquary.

## 1.0.0+mc26.1.2

The 26.1.2 version now has its own version numbers, starting at 1.0.0. The game version comes after the `+`. Nothing else changed since 0.67.1-alpha.

## 0.67.1-alpha+mc26.1.2

First 26.1.2 release, with everything from 0.67.0 except EMI support, Create Mechanical Crafter grids and the deeper Mekanism support. Worlds from the 1.21.1 version don't carry over.

- Fixed: with Ponder installed and no Create, you couldn't join any world (a bug in Ponder's library that Tarbound now works around).
- Fixed: crash at startup next to another mod that carries the same Ponder fix.
- Fixed: some modded multiblock storage and tanks counted their contents more than once.
- Fixed: tar at the very top of the world didn't link up.
- Tar now speeds up in the same dimensions lava does.
- The Classic Cubes resource pack is marked for 26.1.2.
