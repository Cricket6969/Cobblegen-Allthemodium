# ![Cobblegen Allthemodium](docs/images/banner.png)

**Minecraft 1.21.1 · NeoForge · Addon for Cobblegen Galore and Allthemodium**

In Creative mode, look for the **Cobblegen Allthemodium** tab with the gold-framed floating cobblestone icon. All seven items also appear in Functional Blocks.

Upgrade a Netherite generator through three passive tiers, or combine all ten generators to build the **Singularity**. Unobtainium produces 512 cobblestone per second without power. The Singularity matches that at 6,250 FE/t and reaches 65,536 per second at full power.

[Installation](#installation) · [Passive generators](#passive-generators) · [Crafting the Singularity](#crafting-the-singularity) · [Setup](#running-the-singularity) · [Configuration](#configuration)

## Installation

Install the addon and its required mods in the `mods` folder on both the client and server. Use one version of each mod. The following combination was tested together.

| Component | Version |
| --- | --- |
| NeoForge | 21.1.265 |
| Cobblegen Galore | 1.21.1-0.2.9 |
| Allthemodium | 3.2.1 |
| GeckoLib | 4.9.6 |

**Optional:** Install Just Enough Items (JEI) 19.76.1.484 with Mezz Config 0.7.6. Search for `@cobblegenallthemodium` to see the addon's items and crafting recipes.

![In-game lineup on a stone platform. From left to right, Allthemodium, Vibranium, Unobtainium, Singularity and the Creative Energy Source.](docs/images/lineup.png)

*From left to right — Allthemodium, Vibranium, Unobtainium, Singularity and the Creative Energy Source.*

## Passive generators

Place water and lava on opposite horizontal sides of the generator. Put a barrel or another inventory directly above it. The generator holds one stack internally, so keep the inventory clear for continuous production.

Each upgrade uses six matching ingots, a water bucket, the previous generator and a lava bucket. Both empty buckets are returned. The first upgrade uses a Netherite generator from Cobblegen Galore.

| Allthemodium | Vibranium | Unobtainium |
| :---: | :---: | :---: |
| ![Six Allthemodium ingots around a water bucket, Netherite generator and lava bucket](docs/images/recipe-allthemodium.png) | ![Six Vibranium ingots around a water bucket, Allthemodium generator and lava bucket](docs/images/recipe-vibranium.png) | ![Six Unobtainium ingots around a water bucket, Vibranium generator and lava bucket](docs/images/recipe-unobtainium.png) |
| **128 blocks/s** | **256 blocks/s** | **512 blocks/s** |
| 2× Netherite | 4× Netherite | 8× Netherite |

These figures assume cobblestone, 20 ticks per second and the default 20-tick production interval. Other recipes may be slower or consume inputs. Change the passive interval with `tickRate` in `config/cobblegengalore-common.toml`.

## Crafting the Singularity

Both steps use a standard 3×3 crafting table. **Save a separate Unobtainium generator for the second step.** The nine generators used for the core are consumed.

| 1. Generator Core | 2. Singularity Block Generator |
| :---: | :---: |
| ![Three rows of generators from Stone through Vibranium](docs/images/recipe-core.png) | ![A Generator Core surrounded by four metal blocks, three Nether Stars and an Unobtainium generator](docs/images/recipe-singularity.png) |

<details>
<summary>Exact ingredients by row</summary>

![The Generator Core in the Functional Blocks tab](docs/images/core-tooltip.png)

| Row | Generator Core | Singularity Block Generator |
| --- | --- | --- |
| Top | Stone · Copper · Iron | Unobtainium Block · Nether Star · Unobtainium Block |
| Middle | Gold · Emerald · Diamond | Allthemodium Block · Generator Core · Vibranium Block |
| Bottom | Netherite · Allthemodium · Vibranium | Nether Star · Unobtainium Generator · Nether Star |

Every ingredient in the Generator Core column is a generator. The final recipe uses metal **blocks**, not ingots.

</details>

## Running the Singularity

1. **Connect power.** Supply Forge Energy (FE) from any side. New machines start with a 100,000 FE/t limit.
2. **Choose a recipe.** Right-click the machine and put one bucket in each slot. Shift-click works. For cobblestone, use water and lava with no modifier. For Blackstone, use two lava buckets and a Blackstone block in the modifier slot.
3. **Collect the output.** Attach storage or click **Take stack**. The buffer holds up to 1,048,576 items of one type. Empty it before switching products.

![Singularity menu before setup. The water and lava buckets are in the player inventory and the two bucket slots are empty.](docs/images/singularity-menu.png)

*Seeing “No recipe” like this? Move the two buckets from your inventory into the slots marked **Buckets**.*

The Singularity uses the server's Cobblegen Galore recipes. Recipes that consume liquid leave an empty bucket. Pipes can fill or drain an inserted bucket in units of 1,000 mB. To use external input blocks instead, remove both buckets and place the inputs on opposite horizontal sides. A modifier can also go beneath the machine.

- **Power limit** — select a preset, drag the slider and release, or type a whole number and press Enter. Choose **Off** to stop production immediately.
- **Input** measures FE accepted between ticks. **Using** shows FE spent on production. The machine requests up to one productive tick of energy across all faces. It stops drawing when there is no recipe, redstone disables it or the buffer cannot accept the output.
- **Auto-output sides** — toggle up, down, north, south, west and east. Highlighted sides push items. Pipes can still pull from any side.
- **Redstone** — the bottom button cycles between always on, requiring a signal and requiring no signal.

Mining the Singularity with the right tool preserves its contents in the dropped item. Breaking it in Creative destroys the contents.

### How much power do I need?

For cobblestone, quadrupling FE/t doubles output until the configured cap. The Singularity runs independently of the passive generators’ interval.

| Power supplied | Cobblestone per second | Equivalent Unobtainium generators |
| ---: | ---: | ---: |
| 6,250 FE/t | 512 | 1 |
| 25,000 FE/t | 1,024 | 2 |
| 100,000 FE/t | 2,048 | 4 |
| 400,000 FE/t | 4,096 | 8 |
| 1,600,000 FE/t | 8,192 | 16 |
| 6,400,000 FE/t | 16,384 | 32 |
| 25,600,000 FE/t | 32,768 | 64 |
| 102,400,000 FE/t | 65,536 | 128 |

## Testing power in Creative

**Measure a generator.** Place a **Creative Energy Sink** against the generator's output face, or connect an FE cable set to extract from the generator. The sink measures and permanently discards all power delivered to any of its six faces. It never pulls power itself. Use a dedicated test connection to avoid draining a shared network.

Right-click the sink with an empty hand to open **Statistics**. For a sustained reading, let the generator's internal buffer drain, click **Reset Statistics**, then wait for the selected window to fill. The reading includes any cable bottlenecks. The **Energy Input** tab lets you lower the shared limit from its default of 1,000,000,000 FE/t, turn the load off, or control it with redstone. For example, a source set to 100,000 FE/t feeding only a sink limited to 25,000 FE/t should show 25,000 FE/t on both meters.

**Power a machine.** Place a Creative Energy Source beside the Singularity. No cable is needed. Both start at 100,000 FE/t, enough to fill a barrel in under a second. Raise the limits on **both** machines to test higher rates. The source shares up to 1,000,000,000 FE/t across all faces. Both test blocks are in Functional Blocks and require Creative mode to place or configure. Neither has a recipe or drops.

Open the source's **Statistics** tab to see how much FE actually left the block last tick, including cable pulls and direct transfers. On both meters, utilization compares the last completed tick with the configured limit. The graph shows average FE/t per bar from oldest to newest, scaled to the peak tick. The minimum, average and peak include idle ticks.

Choose 1, 5, 10, 30, 60 or 300 seconds, or enter 1–300 under **Seconds** and click **Apply**. Each viewer chooses their own window. One second represents 20 game ticks. History starts when the meter loads and continues while it ticks, even with the menu closed. Only available samples count toward the average. Unloading the block or pressing **Reset Statistics** clears history for everyone without changing the power settings.

## Configuration

Edit `config/cobblegenallthemodium-common.toml` in the server or singleplayer instance and restart.

| Setting | Default | Effect |
| --- | ---: | --- |
| `requirePreviousTier` | `true` | Set to `false` for direct crafting with six ingots, glass on both sides and an empty center. Only the three passive addon recipes change. |
| `defaultPowerLimit` | 100,000 | Initial FE/t limit for a new Singularity |
| `maxEnergyPerTick` | 102,400,000 | Highest selectable FE/t limit |
| `powerAtUnobtainiumSpeed` | 6,250 | FE/t needed for 512 cobblestone per second |
| `maxBlocksPerSecond` | 65,536 | Production cap |
| `outputBufferSize` | 1,048,576 | Maximum stored item count |

**Upgrading from 1.2:** Saved machines keep their existing limits and spend stored energy first. Check the limit before connecting a large network. The old `energyCapacity` setting is retired. Whole buckets from old tanks migrate into available slots. For surplus fluid, insert an empty bucket and click **Recover**. Repeat as needed.

## Building from source

Use JDK 21 and the included Gradle wrapper. The build expects two locally supplied JARs in an `Original_Mods` directory **next to** the project folder.

```text
Original_Mods/
  allthemodium-3.2.1_mc_1.21.1.jar
  cobblegengalore-1.21.1-0.2.9.jar
CobblegenAllthemodium/
  build.gradle
  dev.ps1
```

From the project directory in Windows PowerShell, run the following commands separately. The script downloads and verifies GeckoLib, JEI and Mezz Config. The standalone addon JAR goes in `build/libs/`.

```powershell
.\dev.ps1 build
.\dev.ps1 runGameTestServer
.\dev.ps1 runGameTestServer -PdirectCrafting
.\dev.ps1 smokeClient
.\dev.ps1 runClient -Pjei
```

The smoke client checks models and controls, then exits. The last command opens the playable client.

## Credits

Cobblegen Galore supplies the generation recipes and passive generator behavior. Allthemodium supplies the metals. The passive frames reference Allthemodium's block textures and Cobblegen Galore's Netherite outlet, so resource packs can change their appearance.

The [banner](docs/images/banner.png) and [project icon](docs/images/project-icon.png) are promotional illustrations. The lineup, interface and JEI recipes are in-game screenshots.
