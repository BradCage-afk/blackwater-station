# Blackwater Station

Each room shows how many flooded rooms are next door. Grab 3 cores and get out before the power dies.

An all-Java browser game with an AI that plays it and explains every move.
Rules and roadmap: [SPEC.md](SPEC.md). UI rules: [DESIGN.md](DESIGN.md).

## Run
Needs JDK 21; `./mvnw` fetches Maven.

    ./start.sh     # build, run in the background at http://localhost:8080
    ./stop.sh
    ./mvnw test

## AI results, 1,000 stations each
| | Normal | Expert |
|---|---|---|
| Logic AI | 97.2% | 94.5% |
| Ignore clues, check every room | 5.0% | 3.6% |
| Random moves | 0.0% | 0.0% |

## API
| Request | Body | Result |
|---|---|---|
| `POST /api/games` | `{"seed": 7, "mode": "normal"}`, both optional | 201, new game |
| `GET /api/games/{id}` | | current view |
| `POST /api/games/{id}/move` | `{"room": 3}` | new view |
| `POST /api/games/{id}/scan` | `{"room": 3}` | Normal only |
| `POST /api/games/{id}/ping` | | Expert only |
| `POST /api/games/{id}/brace` | `{"room": 3}` | Expert only |
| `POST /api/games/{id}/agent-step` | | one AI action, its reason, plan odds, belief map |

Errors are problem documents with a readable `detail`: 400 bad input or illegal action,
404 unknown or expired game, 503 server full. Seeds are 0 to 2^53-1.

## Decisions
- The blueprint is public, so exact inference is possible. Bracing does not silence a hazard.
- `PlayerView` omits the seed, which determines the hazards. Live responses never include either.
- After a run the page hides hazards until asked, so a retry is not spoiled.
- The AI looks one action ahead over every layout that fits the clues. It takes only `PlayerView`.
- The server listens on 127.0.0.1 only. Games expire after 2 idle hours; restarting clears them.
- Each action is a form post that redirects back, so refresh and the back button are safe.
- Dark theme only. Fonts come from Google Fonts with local fallbacks.
- Rooms are named by grid position (B3), so names never look like clue numbers. Ids stay internal, and the API uses them.
- Autoplay uses a page refresh. The server takes at most one step per interval, so reloading cannot rush it.
- Using the risk map, AI step or autoplay counts as help, so that run is not a race against the AI.

## Deploy
`render.yaml` and the `Dockerfile` run the game on Render. The `hosted` profile listens publicly on `$PORT`.
Games live in memory, so a restart or sleep clears active runs.

## Campaign
Five sectors of six levels (`src/main/resources/levels.csv`). Each level is a fixed seed that the AI
clears without luck, chosen from 400 candidates per sector and ordered by difficulty (how a simple
one-clue player fares, how many actions it takes). Stars: escape; beat the target time
(15 s + 4 s per AI action); finish with at least the AI's power. AI help caps a run at one star.

## Accounts and data
Players can play as guests, sign up with a nickname and password, or sign in with Google.
Progress, best results and finished runs are stored in a database, and so are sessions, so sign-ins
survive restarts. Locally this is an H2 file in `./data`; in production, set these on Render:

| Variable | Value |
|---|---|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://<pooler host>:5432/postgres?sslmode=require` (Supabase session pooler) |
| `SPRING_DATASOURCE_USERNAME` | `postgres.<project ref>` |
| `SPRING_DATASOURCE_PASSWORD` | the database password |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | from a Google OAuth web client; Google sign-in appears only when both are set |

Flyway creates the tables on first start. Cross-site form posts are refused by `SameOriginFilter`
together with SameSite session cookies, so pages need no CSRF tokens.
