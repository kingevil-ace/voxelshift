# VoxelShift 4.8.0 - NeoForge 26.1.2

Universal Minecraft morph, scaling, possession, and transformation mod by **DarkHunter**.

## Target Environment

- **Branch**: `4.8.0-neoforge-26.1.2`
- **Minecraft**: `26.1.2`
- **Mod Loader**: `NeoForge`
- **Java**: `Java 25`

## Key Features

- **Universal Morph Studio (`M`)**: Browse creatures (adult and baby variants), solid and animated fluid blocks, rider packs, players, owned morphs, and saved combos with a centered 3D live preview, unowned filter, variant selector, extreme scaling (`0.0001x` to `1024x`), and smart 3rd-person camera distance and FOV sliders with instant reset-to-size-default buttons.
- **Chimera Hybrid Lab (`Shift+M`)**: Combine 5 anatomical parts (Body, Head, Arms, Legs, Wings) plus 3 active skills from any creature with automatic socket alignment and Survival unlock progression.
- **Adaptive Voxel Form & Flowing Liquids (`Z` / `X`)**: Clean 1,280-voxel skin particle form adapting into authentic vanilla-model Voxel Boat, Voxel Minecart, Voxel Raft, Ice Sled, 8-legged Climber, or compact 1x1 Cube, plus real multi-block flowing Water & Lava morphs and Elytra stardust flight.
- **Boss-Ready Tools, Possession & Direct Transform (`G` / `H` / `J` / `K` / `L`)**: Directly transform any targeted mob's appearance and locomotion (`L`), shape-swap or body-swap carrying full scale and hitboxes, possess mobs/bosses with UV face-mapped skin imprint, ride any creature, and apply persistent NBT disguises.
- **Authentic Creature Gameplay, Elytra Particle Flight & Ballistic Vision**: Auto-hopping Slimes/Magma Cubes/Rabbits/Frogs, smooth 3D Phantom flight, Villager trading and Piglin self-bartering, Pig/Strider saddle and lure-stick steering, bound ranged weapons with smart aim-assist and live 3D trajectory arc, and Elytra wing dissolve + scattered 3D particle gliding.
- **Survival Progression & Vanilla-Server Safe**: Singleplayer kill-to-unlock progression, built-in Prop Hunt (`/vs prophunt`), server-safe Local Mode on unmodded servers, automatic modded mob/weapon discovery, and bilingual English (`en_us`) + Vietnamese (`vi_vn`).

## Branch Structure

Each Minecraft version and mod loader lives on its own standalone branch using the naming convention `<version>-<loader>-<mcversion>` (for example `4.8.0-fabric-26.2`, `4.8.0-neoforge-26.2`, `4.8.0-fabric-1.21.1`, `4.8.0-forge-1.20.1`, `4.8.0-forge-1.16.5-lite`, `4.8.0-forge-1.12.2-lite`).

## Build

```bash
./gradlew build
```

## License

MIT License - Copyright (c) 2026 DarkHunter. See [LICENSE](LICENSE).
