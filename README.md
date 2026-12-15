# MCA x LOTMCraft (mcalotm)

NeoForge 1.21.1 / Java 21. Requires `mca` 7.8.1+ and `lotmcraft` 1.14+.

## Build on GitHub (no installs)
`libs/` already contains slimmed, class-only copies of both mods, just enough to compile.
Push this folder to a PRIVATE GitHub repo; Actions builds it; download the `mcalotm` artifact from the run.
Play with your REAL lotmcraft and MCA jars in `mods/`, never the slim ones.

## Build locally
1. Put these two jars in `libs/` (compile-only, never bundled):
   - `lotmcraft-1_14.jar`
   - `mca-neoforge-7_8_1-1_21_1.jar`  (your upload ends in `.deactivation`; rename it to `.jar`)
2. Open the folder in IntelliJ/Eclipse as a Gradle project. If there is no Gradle wrapper,
   copy `gradlew`, `gradlew.bat` and `gradle/` from the NeoForge MDK, or run `gradle wrapper`.
3. Check `neoForge { version = ... }` in `build.gradle` matches the NeoForge you run.
4. `./gradlew build` -> `build/libs/mcalotm-0.1.0.jar`
5. Test in a real instance: put lotmcraft, MCA and this jar in `mods/`.
   (`runClient` from the IDE may not load lotmcraft, which nests other mods inside itself.)

## How it works
- ~1 second after an MCA villager first exists, two checks run once and the result is saved:
  1. `beyonderChance` (default 10%) x potential (0.5-1.5) x parent bonus -> Beyonder or not.
  2. If yes: pathway (inherited from a Beyonder parent, else random), then sequence on a skewed curve
     between `highestSequence` and 9.
- Children: parents are looked up in MCA's family tree. Hidden `potential` is blended from both
  parents (same idea as MCA genes). Each Beyonder parent multiplies check 1 by
  `parentBeyonderChanceMultiplier`; the pathway follows a parent with `parentPathwayChance`.
  The result is rolled at birth but only applied once the child is an adult.
- Beyonder villagers get LOTMCraft's own `AbilityUseGoal`. `VillagerFight` publishes their enemy via
  `Mob#setTarget`, hides the danger from MCA's panic trigger, walks them toward it and melees when
  close. Below `fleeBelowHealth` (30%) they run away like normal villagers.
- New players: MCA's destiny screen and LOTMCraft's pathway menu used to open in the same tick and
  overwrite each other. `StartupOrder` shows destiny first and opens the pathway menu once it finishes.

## Commands (op)
- `/mcalotm inspect` - nearest MCA villager within 10 blocks
- `/mcalotm reroll`  - reset it and roll again
