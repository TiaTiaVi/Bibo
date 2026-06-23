# Bibo's Planting Diary — Project Skeleton

Native Android (Java) educational app for ages 5–9: a tomato seed grows into a
fruit across 10 story pages, plus an optional **Plant Health Lab** that scans a
leaf with the camera using OpenCV.

This milestone is the **skeleton only**: project config, state model, and
navigation. No real page content, animations, drag-and-drop, or OpenCV logic
yet — those come in follow-up steps.

\---

## 1\. Architecture (and why)

**Single `MainActivity` + Fragments, with a tiny manual navigator — *not* the
Navigation Component.**

* You asked for explicit "go to page N" calls and an easy-to-debug flow.
`MainActivity` implements `PageHost` and exposes one method, `goToPage(int)`,
that does a `FragmentTransaction.replace(...)`. The entire story order lives in
one `switch` (`createPageFragment`) — one source of truth, no nav-graph XML,
no implicit back-stack surprises.
* The **Lab** is reachable anytime via `openLab()`. It *is* added to the back
stack so its Back button returns you exactly where you were.
* Shared state is a plain **`AppState` singleton** (simpler than a ViewModel).
Every screen is portrait-locked, so the usual "singleton dies on rotation"
caveat doesn't apply during normal play.

If later you want process-death survival, `AppState` can be swapped for a
`ViewModel` + `SavedStateHandle` without touching the fragments (they only read
`AppState.get()`).

### Key files

```
app/src/main/java/com/example/bibo/
├─ MainActivity.java              # Host + navigation (implements PageHost)
├─ PageHost.java                  # Navigation contract: goToPage / openLab / goBack
├─ state/AppState.java            # Singleton game state (all tracked fields)
├─ model/SunlightLevel.java       # enum SHADE / PARTIAL / FULL
├─ model/OutcomeTier.java         # enum DEAD / WEAK / HEALTHY / EXCELLENT
├─ pages/BasePageFragment.java    # Shared stub: title + Next + Open-Lab buttons
├─ pages/Page01TitleFragment ... Page10RecapFragment.java   # 10 page stubs
└─ lab/LabFragment.java           # Plant Health Lab stub (OpenCV goes here later)
```

### AppState fields (the agreed contract)

|Field|Type|Meaning|
|-|-|-|
|`currentPageIndex`|int|1..10 (0 = not started)|
|`plantPartsLearned`|boolean\[4]|flower/stem/leaf/root tapped (Page 3)|
|`quizPage4Complete`|boolean|drag-and-drop quiz done (Page 4)|
|`simWater`|int 0..10|water slider (Page 7)|
|`simSunlight`|SunlightLevel|SHADE/PARTIAL/FULL (Page 7)|
|`simNutrients`|int 0..10|nutrients slider (Page 7)|
|`simulationOutcomeTier`|OutcomeTier?|null until `calculateSimulationOutcome()`|
|`growthStageIndex`|int 0..5|transformation cycle (Page 8)|
|`finalQuizScore`|int|correct answers out of 6 (Page 10)|
|`finalQuizAnswers`|boolean\[6]|per-question correctness, for review|

Helpers: `allPlantPartsLearned()`, `calculateSimulationOutcome()` (placeholder
scoring — tune when Page 7 is built), `reset()`.

\---

\---

## 2\. Audio (res/raw)

All four clips are **original, synthesized in-project, copyright-free** (no
attribution, no licensing — generated from scratch, not sourced anywhere):

|File|What it is|Replace?|
|-|-|-|
|`bgm\\\_title.ogg`|\~18s cheerful looping title melody|optional — usable as-is|
|`sfx\\\_farm\\\_ambient.ogg`|\~10s wind + bird-chirp loop|optional — usable as-is|
|`vo\\\_bibo\\\_intro.ogg`|short **voice-cue chime** (placeholder)|**yes** — record/TTS the real line|
|`vo\\\_uncle\\\_call.ogg`|short two-note "call" chime (placeholder)|**yes** — record/TTS the real line|

The two `vo\\\_\\\*` files are musical cue placeholders because no text-to-speech
engine was available here. The actual spoken wording lives in `strings.xml`
(`page1\\\_vo\\\_bibo\\\_intro`, `page2\\\_vo\\\_uncle\\\_call`) so you can hand it to a narrator
or a free TTS. To swap any clip: drop a file with the **same base name** into
`res/raw` (`.ogg`, `.mp3`, `.wav` all work) and delete the old one — two files
sharing a base name (e.g. `bgm\\\_title.ogg` + `bgm\\\_title.mp3`) is a duplicate-
resource build error. No Java changes needed; `R.raw.\\\*` is extension-agnostic.

\---

## 3\. Build \& run

> The skeleton was authored in a Linux helper environment that has \\\*\\\*no Android
> SDK / emulator\\\*\\\*, so it could not be compiled or launched there. Do the build/
> run from your Android Studio (your `local.properties` already points at your
> SDK). It's standard generated config plus the files above — nothing exotic.

1. Open the `Bibo` folder in Android Studio.
2. Let Gradle sync (it will fetch OpenCV 4.11.0 + AndroidX fragment).
3. Run on an emulator or device (min SDK 24, portrait).
4. **Expected:** launches on **Page 1 of 10 (Title Screen)**. Each page shows an
art-placeholder panel, the page name, a **Next** button, and **Open Plant
Health Lab**. Tapping **Next** walks 1 → 10; page 10's button says **Restart
Story** and loops to page 1. **Open Lab** opens the Lab stub; its **Back**
button returns you to the same page.

If Gradle reports anything, send me the error and I'll fix it.

\---

## 4\. Placeholder art strategy

Every visual is a colored shape + label for now (`@drawable/placeholder\\\_panel`
and the `bibo\\\_\\\*` colors in `res/values/colors.xml`). Swap in real art later by
dropping drawables with the names below — **no logic code changes required.**

### Naming convention

* `bg\\\_\\\*` — full-screen / wide backgrounds
* `char\\\_\\\*` — character sprites (Bibo, Uncle, chicken)
* `plant\\\_\\\*` — plant \& plant-part illustrations
* `ic\\\_\\\*` — small icons (UI, media-key, concept icons)
* `ui\\\_\\\*` — UI chrome (buttons, panels, badges)
* `stage\\\_\\\*` — growth-cycle stage art

### Expected drawable filenames (create/replace these later)

**Global / characters**

```
bg\\\_farm\\\_wide            char\\\_bibo\\\_idle          char\\\_bibo\\\_wave
char\\\_bibo\\\_eating        char\\\_bibo\\\_sleeping      char\\\_bibo\\\_scientist
char\\\_uncle\\\_wave         char\\\_uncle\\\_basket       char\\\_chicken
ui\\\_speech\\\_bubble        ic\\\_audio\\\_on             ic\\\_music\\\_note
ic\\\_help                 ic\\\_back\\\_arrow           ui\\\_progress\\\_dot
```

**Page 1 — Title**

```
bg\\\_title                ui\\\_logo\\\_bibo            ui\\\_btn\\\_go\\\_to\\\_farm
```

**Page 2 — Farm Arrival**

```
bg\\\_farm\\\_path            ic\\\_lab\\\_badge            ic\\\_walk\\\_hint
```

**Page 3 — Plant Parts**

```
plant\\\_tomato\\\_full       plant\\\_part\\\_flower       plant\\\_part\\\_stem
plant\\\_part\\\_leaf         plant\\\_part\\\_root         ic\\\_audio\\\_on
```

**Page 4 — Drag-and-Drop Quiz**

```
plant\\\_tomato\\\_unlabeled  ui\\\_drop\\\_slot            ui\\\_word\\\_chip
ui\\\_btn\\\_done
```

**Page 5 — Why Plants Matter**

```
ic\\\_reason\\\_habitat       ic\\\_reason\\\_air           ic\\\_reason\\\_medicine
ic\\\_reason\\\_food
```

**Page 6 — Tomato Tasting**

```
bg\\\_field                char\\\_bibo\\\_eating        plant\\\_tomato\\\_fruit
```

**Page 7 — Planting Simulation**

```
ic\\\_input\\\_soil           ic\\\_input\\\_seed           ic\\\_input\\\_water
ic\\\_input\\\_sunlight       ic\\\_input\\\_nutrients      ui\\\_plant\\\_pot
ui\\\_slider\\\_track         ui\\\_toggle\\\_check
stage\\\_result\\\_dead       stage\\\_result\\\_weak       stage\\\_result\\\_healthy
stage\\\_result\\\_excellent
```

**Page 8 — Growth Dream Sequence**

```
bg\\\_dream                stage\\\_seed              stage\\\_sprout
stage\\\_seedling          stage\\\_flowering         stage\\\_fruit
ui\\\_btn\\\_grow
```

**Page 9 — Educational Video**

```
ui\\\_video\\\_frame          ic\\\_play                 ic\\\_video\\\_controls
```

**Page 10 — Final Recap Quiz**

```
ic\\\_q\\\_order\\\_stages       ic\\\_q\\\_multiple\\\_choice    ic\\\_q\\\_tap\\\_part
ic\\\_q\\\_true\\\_false         ic\\\_star\\\_filled          ic\\\_star\\\_empty
ui\\\_btn\\\_great\\\_job
```

**Media/Interaction key icons (bottom legend)**

```
ic\\\_key\\\_text    ic\\\_key\\\_voice   ic\\\_key\\\_music   ic\\\_key\\\_image
ic\\\_key\\\_anim    ic\\\_key\\\_video   ic\\\_key\\\_camera
ic\\\_key\\\_tap     ic\\\_key\\\_swipe   ic\\\_key\\\_dragdrop
ic\\\_key\\\_slider  ic\\\_key\\\_toggle  ic\\\_key\\\_scan
```

Replace `placeholder\\\_panel.xml` usages and these names incrementally — the
fragments reference layouts, and layouts reference these drawable names, so
art swaps never touch `.java` logic.

