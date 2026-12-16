# Arbor Minimap

A client-side minimap mod for [Arbor](https://github.com/Arborworks/arbor). It draws a corner map of the terrain around you, like a paper map: height shading, water tint, an arrow for the way you face, a north marker, your coordinates and a zoom key. It only draws what the game has already loaded (no caves, underground or entities, so there is no X-ray).

![The minimap beside a lake](docs/minimap.png)

## Use

- **M** cycles the zoom: 1:1, 1:2, 1:4. (The key can be rebound in the game's controls.)
- A server can turn the map off with the server policy `minimap` set to `surface` (the default, map shown) or `off`. When it is off, the mod tells you why instead of drawing. The map waits up to two seconds after joining for the server's answer, so a server that turns it off is obeyed before anything is drawn. There is no setting that overrides the server. The Nether (a bedrock roof) is not mapped. The map shrinks on a small window or large GUI scale to fit, and the bottom-left corner and top-right corner leave room for the chat and the effect icons.

## In the game

The map in the top-left corner, at the default size (80 px). The compass letters sit on the rim, the arrow shows the way the player faces, and the panel underneath shows the coordinates, the compass direction the player faces (here NW) and the zoom (1:1):

![The default minimap in the top-left corner: a round terrain map with N, E, S, W on the rim and the coordinate panel X 208, Y 64, Z 528 below it](docs/media/minimap-corner-80.png)

A close-up of the same map and its coordinate panel:

![Close-up of the round map: height-shaded terrain, a blue water edge, trees, the white arrow and the coordinate panel](docs/media/minimap-closeup.png)

With `size=128` in `config/arbor-minimap.properties` (or in the Configure Minimap screen below) the same view fills a bigger disc:

![The minimap at size 128 in the top-left corner, showing more of the surrounding terrain](docs/media/minimap-corner-128.png)

Pressing **M** once switches from 1:1 to 1:2: the map shows a larger stretch of land in the same disc, but only as far as the game has loaded chunks around the player:

![The minimap at zoom 1:2, with 1:2 in the coordinate panel](docs/media/minimap-zoom-1-2.png)

### Mods screen and settings

The **Mods** button on the pause menu (and the title screen) lists the minimap as a client mod:

![The Arbor mods screen listing Minimap v0.1.0 as a client mod, with the buttons Configure Minimap, Open mods folder and Done](docs/media/minimap-mods-screen.png)

**Configure Minimap** edits the three settings (corner, size and zoom-key). Save writes `config/arbor-minimap.properties`, and a new size or corner applies at once, with no restart:

![The Minimap config screen with the fields corner (top-left), size (80) and zoom-key (M), and the buttons Save and Back](docs/media/minimap-config-screen.png)

The screenshots come from the real 26.3 client with Arbor running headless (Xvfb, software OpenGL), on a generated world (seed 7).

## Install

Requires Arbor 0.7.0 or later (checked against 0.8.0). Drop `arbor-minimap.jar` in the Arbor mods folder and start the game.

## Build

Needs a JDK 25 for Gradle (`JAVA_HOME`); the mod targets Java 21. The mod compiles against the Arbor API jar (`api-<version>.jar`, built from Arbor `ClientWorld.topHeight` or later), which is not bundled because Arbor provides it at run time.

```
git clone https://github.com/Arborworks/arbor ../arbor     # or any checkout with ClientWorld.topHeight
(cd ../arbor && ./gradlew :api:jar)
./gradlew check                                             # builds build/libs/arbor-minimap.jar and runs the checks
```

The API is found by, in order: `-ParborApi=<path to the jar>`, `-ParborDir=<Arbor checkout>` (uses its `api/build/libs`), or a sibling checkout at `../arbor`. `./gradlew check` runs `MinimapTest` (pure-logic checks on shading, water, the arrow, zoom, policy and compass; no game needed).

## License

MIT, see [LICENSE](LICENSE).
