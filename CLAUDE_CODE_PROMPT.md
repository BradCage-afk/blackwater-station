# Project: Hunt the Wumpus (Java + Spring Boot) with an AI Agent, then Dungeon Descent

You are building a single-player browser game with a Java backend and a polished, atmospheric UI. Work in phases. Finish and verify each phase before starting the next. Keep scope tight: simple architecture, high polish.

## Goals

- Java owns all game rules, state, and AI. The frontend only renders state and sends player actions.
- Beautiful, consistent UI driven by a `DESIGN.md` that you write first.
- Phase 1 is a Wumpus game that is playable by a human and also solvable by an AI agent (watch mode).
- Phase 2 is a roguelite called Dungeon Descent that reuses the engine pieces from Phase 1.

## Tech stack

- Java 21, Spring Boot 3.x, Maven.
- Static frontend served from `src/main/resources/static`: plain HTML, CSS, and vanilla JS (ES modules). No frontend build step. Use `<canvas>` or SVG for the cave map.
- REST endpoints returning JSON. No database, no WebSockets. Game state is kept in memory, keyed by a game id.
- JUnit 5 for engine and agent tests.

## Step 0: Write DESIGN.md first

Before any code, create `DESIGN.md` at the repo root and treat it as the source of truth for all UI work. It must define:

- **Mood**: dark, atmospheric cave / field-journal aesthetic. Minimal, elegant, not cluttered.
- **Palette**: CSS variables for background, surface, text, muted text, accent, danger, safe, and a warm "torch light" highlight. Include a light-theme variant only if cheap.
- **Typography**: one display font and one body font (Google Fonts with fallbacks), a type scale, and usage rules.
- **Spacing, radius, and shadow tokens.**
- **Components**: room node (unknown / visited / safe / suspected / danger / player), percept log entry (journal style), action buttons, status bar (arrows left, moves, score), modal (win / lose), belief-map heatmap overlay.
- **Motion rules**: durations and easing for room reveal, player movement, fog fade, arrow shot, and death / win. Respect `prefers-reduced-motion`.
- **Accessibility**: contrast targets, keyboard controls, focus states, ARIA labels for the map and log.

Then implement the design tokens in `static/css/tokens.css` and use them everywhere. No hard-coded colors in component CSS.

## Phase 1: Hunt the Wumpus

### Game rules (classic, configurable)

- The cave is a graph of rooms (default: 20 rooms in a dodecahedron-style layout, each room connected to 3 others; also support a grid-style 4x4 or 5x5 mode via config).
- Hazards: 1 Wumpus, 2 bottomless pits, 2 super-bat rooms (bats carry the player to a random room).
- Percepts, returned only for the player's current room: breeze (adjacent pit), stench (adjacent Wumpus), flutter (adjacent bats). Gold optional in grid mode.
- Actions: move to an adjacent room; shoot an arrow into an adjacent room (limited arrows, default 3). A miss may wake the Wumpus, which then moves.
- Win: kill the Wumpus (or grab the gold and exit in grid mode). Lose: fall into a pit, get eaten, or run out of arrows with the Wumpus alive.
- Seeded RNG: every game takes an optional seed so runs are reproducible. Starting room is always safe.

### Backend architecture

Packages under `com.example.wumpus` (adjust name as needed):

- `engine`: `Cave`, `Room`, `GameState`, `GameEngine`, `Action`, `Percepts`, `GameConfig`. Pure Java, no Spring dependencies, fully unit-testable.
- `agent`: `Agent` interface, `LogicAgent` (see below), `BeliefMap`.
- `web`: REST controllers, DTOs, and a `GameService` holding games in a `ConcurrentHashMap`.

**Critical rule:** the API must never leak hidden information (hazard locations) to the client during a live game. DTOs expose only what the player has discovered. Reveal the full map only after the game ends.

### Endpoints

- `POST /api/games` with `{ mode: "cave" | "grid", seed?: number }` creates a game and returns its initial view.
- `GET /api/games/{id}` returns the current player view.
- `POST /api/games/{id}/move` with `{ room }`.
- `POST /api/games/{id}/shoot` with `{ room }`.
- `POST /api/games/{id}/agent-step` makes the AI agent take one action and returns the new view plus the agent's belief map and a one-line explanation of its reasoning.
- `POST /api/games/{id}/agent-run` optional: runs the agent to completion and returns the action log for replay.

Validate inputs and return clear 400/404 errors. Add a global exception handler.

### AI agent (the showpiece)

Implement `LogicAgent` as a knowledge-based agent:

1. Maintain a knowledge base about each room: pit / Wumpus possibilities.
2. Use propositional-style inference (or constraint enumeration over consistent worlds, which is simpler and exact for small caves) to classify every room as **safe**, **dangerous**, or **unknown**, and compute a **probability of danger** for unknown rooms.
3. Policy: move to a known-safe unvisited room; otherwise, if the Wumpus location is deduced and in line of fire, shoot; otherwise take the lowest-risk move.
4. `BeliefMap` returns per-room: status, pit probability, Wumpus probability. The frontend renders this as a heatmap overlay.
5. Every decision comes with a short human-readable explanation (for example: "Room 7 is safe because rooms 3 and 12 showed no breeze").

Write JUnit tests for: percept generation, hazard placement validity (start room safe, hazards never overlap illegally), seeded reproducibility, win and lose conditions, and agent correctness (the agent never walks into a deducible-safe-violating room in fixed-seed scenarios). Add a simulation test that runs the agent over 1,000 seeds and prints win rate, average moves, and death causes.

### Frontend (follow DESIGN.md strictly)

- Home screen: title, "New Game", mode select (cave / grid), optional seed field, and a "Watch AI play" toggle.
- Game screen: cave map with fog of war and animated reveals, a journal-style percept log, a status bar, and clear move / shoot controls (click a room, and use a "Shoot" toggle). Keyboard support too.
- AI mode: step button, auto-play with speed slider, and a toggle for the belief-map heatmap and explanation panel.
- End screen: win / lose modal with a full map reveal and stats, with a "Play again" and "Same seed again" option.
- Smooth, restrained animations per the motion rules. Fully responsive down to mobile width.

### Phase 1 definition of done

- `mvn test` passes.
- `mvn spring-boot:run` serves the game at `http://localhost:8080`.
- A human can play a full game; the AI can play a full game step by step; no hidden info leaks in network responses (verify in a test).
- README with setup, run instructions, API summary, and screenshots placeholders.

## Phase 2: Dungeon Descent (start only after Phase 1 is done)

A single-player turn-based roguelite on a small grid. Reuse from Phase 1: seeded RNG, grid generation helpers, fog of war, the Spring Boot + static frontend setup, and `DESIGN.md` (extend it with new tokens, and keep the same visual family).

### Core loop

- A run has 8-10 floors, each a small procedurally generated grid (rooms and corridors, generated by Java: BSP or cellular automata).
- Player moves one tile per turn; bump-to-attack; enemies act after each player action.
- Fog of war with line-of-sight reveal.
- Enemy types (start with 5): chaser (BFS pathing), archer (keeps distance, ranged), bomber (explodes on contact or after a delay), sentinel (stationary with a threat zone), and a floor boss. Show enemy intent (telegraphed next action) in the UI.
- After each floor, offer a **pick 1 of 3 upgrades** (about 15 upgrades to start: max HP, damage, dash, shield, vision radius, lifesteal, and so on). Run state tracks upgrades and stacking.
- Optional hook from Phase 1: some floors contain hidden hazards with percept hints (a "breeze"-style warning), so deduction matters.
- Permadeath. Show a run summary screen with floor reached, kills, upgrades, and the seed.

### Endpoints (sketch)

`POST /api/runs`, `GET /api/runs/{id}`, `POST /api/runs/{id}/move`, `POST /api/runs/{id}/attack`, `POST /api/runs/{id}/pick-upgrade`, `POST /api/runs/{id}/wait`.

The engine resolves each turn deterministically from the seed and the action log, and the tests cover enemy AI, turn order, upgrade stacking, and floor generation validity (always connected, with a reachable exit).

### Phase 2 definition of done

- Fully playable 8-10 floor run with one boss and 15 upgrades.
- Tests for generation connectivity, pathfinding, and turn resolution.
- UI consistent with `DESIGN.md`, with enemy intent display, hit and damage feedback, and an upgrade-pick screen.

## Working agreements

- Start by outlining your plan and the project structure in a short message, then proceed phase by phase.
- Commit after each meaningful step with clear messages.
- Prefer simple, readable code over clever abstractions. Keep classes small and the engine free of framework dependencies.
- Do not add features beyond this spec without asking.
- If something in this spec is ambiguous, make a sensible choice, note it in the README under "Decisions", and continue.
- At the end of each phase, summarize what was built, how to run it, and what is left.
