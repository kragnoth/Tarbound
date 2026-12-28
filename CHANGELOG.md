# Changelog (1.21.1)

## 0.68.0-alpha

The Create features of the 26.1.2 version. They turn on by themselves when Create 6 is installed, and each has a switch in the new `create` section of the server config.

- New: put a Reliquary on a mixer or press and it works the basin beneath.
- New: put a Reliquary right on a crushing wheel and it feeds the gap between the wheels.
- New: put a Reliquary on a Blaze Burner and Spirit heats it while the basin on top needs it, for what a lit furnace costs. Superheating still takes blaze cakes.
- New: contracts for sequenced assembly (tracks, sturdy sheets, precision mechanisms). Give each press, spout, deployer and saw station a Reliquary with the contract, and the radio brings the parts and carries the item between them.
- New: put a packager on the radio and packages are opened into storage.
- New: a Display Link on the radio shows storage, the running jobs or the Spirit left on a display board.
- New: the Config button in the mod list opens NeoForge's config screen. Server settings are changed there while you're in a world.
- Fixed: loading a crafter grid that reached into an unloaded chunk loaded that chunk. The job now waits and says why.
- Fixed: the + in JEI and EMI ignored the recipe's pattern when a Create Mechanical Crafter was bound. It now lays one craft out over the whole grid, as a contract does. Patterns with more than 16 filled spots (a crushing wheel) work too.
- New setting: `machinesArentStorage`, in the new `create` section of the server config. Create's machines and packagers join the pool when they touch the tar, so the radio can put your wheat away in a millstone. Turn this on and they stay out until they get a Reliquary. It's off by default, because bases that use a basin or the like as storage would lose it from the pool (the items stay in the block).
