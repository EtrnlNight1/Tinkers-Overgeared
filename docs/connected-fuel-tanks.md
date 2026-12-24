# Connected fuel tanks

## Building and using a tank

Use the existing Neo Tinkers Seared Fuel Tank or Scorched Fuel Tank. Place matching blocks face to face and fill the entire footprint, including the middle of a 3×3 floor. Height is independent of the footprint. The preview permits 32 layers. A lone block keeps its normal model. Gauges and ingot tanks keep their existing behavior.

### Adding a layer

Build the first floor by hand. With matching tanks in hand, right-click any exposed top face of that floor. The next floor follows the full width and depth of the connected tank. Click the underside to extend downward. For a partly built top layer, click the exposed face beneath any gap.

You can stack one fuel tank on another with a normal right-click, even if the tank contains lava. Right-clicking with a fuel tank places it. Use a bucket to move fluid between tanks.

- Survival consumes the missing blocks from the held stack. A new 3×3 layer needs nine. With one tank already there it needs eight. A 2×3 layer with two already there needs four.
- Existing tanks stay in place and keep their contents. Creative mode can build a layer from a single held tank.
- Sneak or click a side face to place a single block. A short stack, blocked cell or incompatible tank also leaves just the normal single placement.
- The server processes the layer as one placement event. A cancelled placement restores the blocks and the held stack.

| Width × depth | One layer | Three layers |
| --- | ---: | ---: |
| 1×1 | 4,000 mB | 12,000 mB |
| 1×2 or 2×1 | 8,000 mB | 24,000 mB |
| 1×3 or 3×1 | 12,000 mB | 36,000 mB |
| 2×2 | 16,000 mB | 48,000 mB |
| 2×3 or 3×2 | 24,000 mB | 72,000 mB |
| 3×3 | 36,000 mB | 108,000 mB |

Access any block with a bucket or a fluid pipe. Sneak and right-click with an empty main hand for a readout in mB. The controller fuel bar and comparator report combined storage. A Smeltery or Foundry still needs a valid wall with a fuel tank in it. The controller can draw from the rest of that connected tank through the wall.

## Behavior at the edges

- At the end of a server tick, adjacent tanks of the same kind form complete rectangles. Starting at the lowest northwestern block, the algorithm extends east, then south, then up. An L shape or a larger build can contain multiple rectangles. Leave a gap to keep tanks permanently independent.
- A tank accepts one fluid, including its component data. Adjacent tanks holding different fluids stay separate. Emptying one lets the compatible blocks join again.
- The server fills lower layers first. Shares on a partially filled floor differ by at most 1 mB. A transfer simulation leaves them unchanged.
- Neo Tinkers stores each share in its own block entity. A normal drop contains that share. Breaking a full bottom block takes 4,000 mB out of the structure even if the top looks empty. Placing the item back restores its share.
- The loaded blocks regroup across chunk loads and unloads. Unloaded blocks retain their contents on disk. Players can access the loaded portion.

## Rendering

The connected shell uses the Mod Rim lid tiles and the side-window masks at 16 pixels per block. Seared and Scorched each have their own lid and brick colors. The renderer omits internal walls. The moving fluid uses Mantle's renderer. Place a single tank to see Neo Tinkers' original model.

The repository includes the ready-to-use sprites. The optional `tools/ImportTankArt.java` tool imports the artist's lid tile folder and tank references. It expects `tiles/seared_classic` and `tiles/scorched` in the first directory and `Smeltery - Seared` and `Foundry - Scorched` in the second. The normal build does not require those source folders.

## Repeat the in-game test

From PowerShell in the repository, run `.\gradlew.bat runClient -PtankSmoke`. The test opens a new singleplayer world in the development run directory, builds both controller types, runs fluid and block checks, takes screenshots in `run/screenshots`, and closes the client. Look for `TANKCHECK RESULT PASS` in the console. Add `-PtankReload` to reopen the same new world for persistence checks. If NeoForge warns about experimental settings in the test world, choose **Create Backup and Load**.

The test code is opt-in and excluded from the distributed JAR.
