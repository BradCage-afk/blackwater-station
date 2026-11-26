# Blackwater Station: design

Source of truth for all UI. Tokens live in `src/main/resources/static/css/tokens.css`;
component CSS uses tokens only, never literal colours.

## Mood
A drone operator's console in a drowned building: deep green-black water, one warm lamp, calm
instruments. Quiet and legible. No decorative gauges, scanlines or fake data.

## Palette (dark only)
| Token | Use |
|---|---|
| `--color-bg`, `--color-surface`, `--color-surface-raised` | water, panels, raised controls |
| `--color-line` | corridors, control borders |
| `--color-text`, `--color-muted` | primary and secondary text |
| `--color-accent` | sonar, links, selected mode |
| `--color-lamp` (`--color-on-lamp` text) | the drone, title, focus, one primary button per screen |
| `--color-safe`, `--color-suspected`, `--color-danger` | room knowledge, always with a symbol too |

## Typography
Display: Saira Extra Condensed 600, for titles, room numbers and power. Body: Atkinson
Hyperlegible 400/700. Scale: `--text-sm`, `md`, `lg`, `xl`, `hero`. Body lines stay under 60ch.

## Spacing, radius, shadow
Use `--space-1` to `--space-6`. Panels `--radius-md`, controls `--radius-sm`.
Nothing casts a shadow.

## Components
| Component | Rules |
|---|---|
| Room node | 44px minimum target, number always visible |
| Unknown | dashed `line` outline |
| Visited | solid `surface-raised`, reading symbols below |
| Known safe | `safe` outline and tick |
| Suspected | `suspected` outline and `?` |
| Danger | `danger` outline and hazard symbol |
| Braced | double outline and crossbar |
| Core | diamond marker, hollow once collected |
| Airlock | square node labelled Airlock |
| Player | filled `lamp` node with soft lamp halo |
| Log entry | journal line: room, readings in words, power spent; newest first |
| Action buttons | Normal: Move, Scan. Expert: Move, Ping, Brace, Mark. Cost shown; disabled reason in text |
| Status bar | power with a segmented charge (danger colour at 4 or less), cores, Leave |
| Normal room | grid name above, flooded-neighbour count inside once visited |
| Tutorial | lesson panel; dashed lamp ring on the target room, lamp outline on the target button |
| Side tabs | Play, Journal, Help; CSS radio tabs, Play after every action |
| Goal and senses | goal in bold; each reading explained without naming rooms |
| Guide | on the home page and expandable during a run |
| Ending panel | outcome, cause, seed, New station, Retry; hazards shown only on request |
| Drone art | top-down quadcopter: four spinning rotors, front lens, red and green nav lights, lamp pool |
| Victory lap | a smaller signature drone writes "Made by Anshuman" in the win panel |
| Risk map | five `--heat-*` fills plus a percentage; unknown rooms only |
| AI tools | AI step, Autoplay (Pause and speed while running), Risk map |

## Motion
| Event | Token |
|---|---|
| First arrival only: page dark, drone's lamp sweeps the station, lights flicker on | `--time-intro` |
| Home signature: drone flies in, its lamp writes "Made by Anshuman", parks, pings once | `--time-credit` |
| Parked drone hover, rotor spin, nav-light blink | `--time-hover`, `--time-rotor`, `--time-blink` |
| Button press | `--time-press` |
| Drone moves, lamp follows | `--time-move` |
| Room reveal, fog fade | `--time-reveal` |
| One sonar ring, two rooms wide | `--time-sonar` |
| Win: lamp brightens. Loss: lamp fades | `--time-ending` |

All use `--ease-drift`. `prefers-reduced-motion` sets every duration to zero.
Only the signature drones loop (gentle hover, rotors, nav lights), after its one flight.

## Accessibility
- Text contrast at least 4.5:1; controls and map outlines at least 3:1.
- Map is a form of real buttons; each name states room, knowledge and adjacency.
- Log uses `role="log"`; the outcome is a status region above it.
- Tab reaches rooms, Enter acts; access keys S, P, B, M and A (Alt plus the key on most Windows browsers).
- Visible `lamp` focus ring. Colour is never the only signal.

## Layout
Desktop: map left, status/actions/log right. Below 48rem: status, map, actions, log in one column.
