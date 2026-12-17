# Changelog

## Unreleased

- The server's off switch is obeyed from the first frame: after each join the map is held back for 2 seconds until the server's `minimap` policy arrives (a vanilla server or one that never answers gets the map after that); a policy that turns the map off is not undone by the policy later going missing in the same session; the policy is forgotten and the note shown again on every join or server switch; if the loader cannot report policies the map stays off. The zoom key does nothing while the map is off.
- The Nether is not mapped (its top block is the bedrock roof); the map is cleared on every dimension change and every join.
- Cost: the map is recomputed about ten times a second while walking (it was every block of movement, with new arrays each time), once a second when standing still, and at once on a zoom, size or dimension change.
- The map shrinks to fit a small window or a large GUI scale and keeps clear of the chat (bottom-left), the status-effect icons (top-right) and, where the screen is wide enough, the hotbar and boss bars.
- Text is drawn on a 80% dark backing (letters N/E/S/W and "loading..." had none) and lighter colours, so every label has a contrast of at least 4.5:1 on any terrain.
- Built and checked against Arbor 0.8.0 (the mod still needs 0.7.0 only). 49 more pure-logic checks (102 in all).

- A `check` workflow is run by localci (`./gradlew check` against Arbor main's API jar).

## 0.1.0 (2026-12-13)

- First release. Requires Arbor 0.7.0 (client mod).
- A round corner map of the loaded terrain: height shading, water tint, facing arrow, north marker, coordinates, compass direction and a zoom key (M: 1:1, 1:2, 1:4).
- Settings screen (corner, size, zoom key) from the Mods screen; the server policy `minimap` can turn the map off.
- Draws only what the game has loaded; no caves, entities or other X-ray. It stores only `config/arbor-minimap.properties`; removing the jar leaves nothing else.
