# Blackwater Station: spec

An original single-player deduction game. Java owns rules, hidden state and AI, and renders the pages and SVG.
Java 21, Spring Boot 3.5, Maven, JUnit 5. No JavaScript, database or WebSockets.

## Shared rules
- 16 rooms, connected, 2-4 corridors each, with no dead ends: losing any one room never cuts the map in two.
  Blueprint and 3 cores are public. Room 0 is the airlock.
- The airlock, its 3 neighbours and core rooms are never hazardous. Cores are not next to the airlock.
- Cores are collected on entry. Return to the airlock with all 3 to win.
- Lose by entering a hazard, or by reaching 0 power without winning.
- Fairness (public): a hazard-free tour leaving 3 power always exists, the shortest tour is always blocked,
  it is at least 10 moves, and at least two cores cannot be reached through initially known-safe rooms alone. Fair layouts are equally likely.

## Normal (default)
- 6 flooded rooms. Each visited room shows how many connected rooms are flooded.
- 17 power. Move 1; Scan 2 (is this connected room flooded?).

## Expert
- 2 each of hull breach, live cable, unstable chamber. Clues say which types are next door.
- 18 power. Move 1; Ping 2 (counts hazards within 2 corridors, once per room); Brace 5 (a connected
  unvisited room becomes safe to enter; clues do not change); Mark is a free note.

## Packages
`engine` (no Spring), `agent` (sees `PlayerView` only), `web` (API, pages, tutorials).

## Stages
1. [x] Spec, design, skeleton
2. [x] Engine
3. [x] API
4. [x] Playable map
5. [x] AI, 1,000-station simulation
6. [x] Normal rules, tutorials, Beat the AI
7. [x] Risk map, autoplay, Leave and Resume, polish
