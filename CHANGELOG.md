# Changelog

## Unreleased

- A `check` workflow is run by localci (`./gradlew check` against Arbor main's API jar).

## 0.1.0 (2026-12-13)

- First release. Requires Arbor 0.7.0 (client mod).
- A round corner map of the loaded terrain: height shading, water tint, facing arrow, north marker, coordinates, compass direction and a zoom key (M: 1:1, 1:2, 1:4).
- Settings screen (corner, size, zoom key) from the Mods screen; the server policy `minimap` can turn the map off.
- Draws only what the game has loaded; no caves, entities or other X-ray. It stores only `config/arbor-minimap.properties`; removing the jar leaves nothing else.
