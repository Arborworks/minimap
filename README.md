# Arbor Minimap

A client-side minimap mod for [Arbor](https://github.com/Arborworks/arbor). It draws a corner map of the terrain around you, like a paper map: height shading, water tint, an arrow for the way you face, a north marker, your coordinates and a zoom key. It only draws what the game has already loaded (no caves, underground or entities, so there is no X-ray).

![The minimap beside a lake](docs/minimap.png)

## Use

- **M** cycles the zoom: 1:1, 1:2, 1:4. (The key can be rebound in the game's controls.)
- A server can turn the map off with the server policy `minimap` set to `surface` (the default, map shown) or `off`. When it is off, the mod tells you why instead of drawing.

## Install

Requires Arbor 0.7.0 or later. Drop `arbor-minimap.jar` in the Arbor mods folder and start the game.

## Build

Needs a JDK 25 for Gradle (`JAVA_HOME`); the mod targets Java 21. The mod compiles against the Arbor API jar (`api-<version>.jar`, built from Arbor `ClientWorld.topHeight` or later), which is not bundled because Arbor provides it at run time.

```
git clone https://github.com/Arborworks/arbor ../arbor     # or any checkout with ClientWorld.topHeight
(cd ../arbor && ./gradlew :api:jar)
./gradlew check                                             # builds build/libs/arbor-minimap.jar and runs the checks
```

The API is found by, in order: `-ParborApi=<path to the jar>`, `-ParborDir=<Arbor checkout>` (uses its `api/build/libs`), or a sibling checkout at `../arbor`. `./gradlew check` runs `MinimapTest` (53 pure-logic checks on shading, water, the arrow, zoom, policy and compass; no game needed).

## License

MIT, see [LICENSE](LICENSE).
