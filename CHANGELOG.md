# Changelog (1.21.1)

## Next version

- Fixed: the + in JEI and EMI ignored the recipe's pattern when a Create Mechanical Crafter was bound. It now lays one craft out over the whole grid, as a contract does. Patterns with more than 16 filled spots (a crushing wheel) work too.
- New setting: `machinesArentStorage`, in the new `create` section of the server config. Create's machines and packagers join the pool when they touch the tar, so the radio can put your wheat away in a millstone. Turn this on and they stay out until they get a Reliquary. It's off by default, because bases that use a basin or the like as storage would lose it from the pool (the items stay in the block).
