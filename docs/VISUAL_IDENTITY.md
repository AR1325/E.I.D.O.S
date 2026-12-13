# EIDOS · Visual identity

## Brand idea
EIDOS (Engine for Insight, Discovery, Organization and Synthesis) expresses the structure and essence that emerge when separate pieces of knowledge become connected. Its visual language is a branching network: small points, fine paths, junctions and quiet negative space.

## Visual direction: dark mineral interface
The interface combines a deep obsidian foundation, mineral-green accents and warm, readable text. The overall canvas stays calm and mostly matte. Depth is reserved for a few important interactive elements.

- Background: near-black green/charcoal, never pure black.
- Primary accents and selected labels: mineral green (#76B7AA).
- Main text: warm porcelain (#E8EEE9); secondary text: mist (#A6B6B0).
- Ordinary cards and content surfaces remain restrained and mostly opaque/matte.
- Avoid neon, excessive gradients, ornamental droplets, constant shimmer and glossy clutter.

## Selective Liquid Glass
Liquid Glass is an interaction material, not a global theme and not a decorative overlay applied to every card.

Use it sparingly on focal controls that should feel close and tangible:
- The primary floating add button.
- A small number of prominent floating actions or contextual controls.
- A selected overlay/menu control when it visually sits above moving content.

The glass surface should behave like translucent acrylic: content behind it remains perceptible and is optically softened, warped or refracted near the surface; edges catch restrained highlights; subtle movement responds to touch or scrolling. It should not look like a static grey blur panel or a button with a water-drop icon.

Performance rules:
- Prefer a localized shader/render effect or a restrained platform-supported effect only on these few controls.
- Never blur or distort the entire screen continuously.
- Keep a clean fallback for devices or rendering paths that cannot support the effect.
- Avoid per-frame allocations and expensive full-screen offscreen layers.
- Preserve legibility and touch feedback while the background moves.
- Test thermal cost, frame pacing and battery impact on the Galaxy A55 before enabling richer effects by default.

## Palette
| Token | Hex | Use |
|---|---|---|
| Obsidian | #0B1214 | Deepest background |
| Background | #101719 | Main app background |
| Deep surface | #192326 | Base content surface |
| Mineral teal | #76B7AA | Primary actions and accents |
| Warm porcelain | #E8EEE9 | Main text |
| Mist | #A6B6B0 | Secondary text |
| Muted branch | #54756F | Fine paths |
| Glass highlight | #3376B7AA | Localized acrylic reflection |
| Glass edge | #6676B7AA | Localized acrylic edge |

## Symbol
- Abstract, compact, geometrically balanced branching mark.
- Fine, consistent strokes with rounded endpoints.
- Small mineral-toned nodes; a slightly emphasized junction represents synthesis.
- No letters inside the symbol and no stock brain imagery.

## Product interface principles
1. The network motif belongs to the product language, not as wallpaper on every screen.
2. A graph view must render actual stored nodes and typed relationships. Never present a decorative network as if it represented the user's real memories.
3. Capture should remain immediate and uncluttered.
4. Exploration should reveal connections progressively, with evidence and provenance accessible.
5. Conversation should be grounded in retrieved memories and show sources.
6. The home screen should feel like an intelligent workspace, not a CRUD database or generic chat wrapper.
7. Use responsive layouts. Compact devices must not clip header actions, long labels, or memory metadata.
8. Keep the interface local-first and private. No cloud-dependent UI.
9. Motion should be subtle and purposeful. Glass response is localized to selected controls.

## Launch identity
The launcher icon contains only the abstract branching symbol. The splash composition reuses the same symbol and adds EIDOS, INTELLIGENCE APPLICATION, and A NEW FRAMEWORK FOR INTELLIGENCE.

## Implementation boundary
The current branching mark is identity artwork, not a representation of stored memories. The connection explorer reads persisted memories and typed relationships. A spatial graph canvas can be added later only when its node positions and edge semantics are backed by real data.
