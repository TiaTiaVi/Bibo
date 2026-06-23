# Bibo's Planting Diary — Review & Changes

## What I checked
- **Storytelling / narration flow:** Each of the 10 pages plays its own narration
  (device Text-To-Speech via `Narrator`) on enter and stops it on leave, with music
  ducking while speaking. The story flows logically: Title → Farm/Uncle → Plant Parts →
  Label Quiz → Why Plants Matter → Tomato Tasting → Planting (germination) → Life-Cycle
  Dream → Quiz → Celebration. Continuity is good (no audio overlap between screens).
- **Factual accuracy:** Correct. Germination is taught as needing **water, air, warmth**
  (not sunlight) and growth as needing **water, air, sunlight, nutrients** — scientifically
  right. Plant parts, photosynthesis ("takes in carbon dioxide, releases oxygen"), and the
  life cycle (seed→sprout→plant→flower→fruit→new seeds) are all accurate.
- **Resources:** All 79 drawables, colors, strings, and raw files referenced by the
  layouts/code exist — no missing-resource build errors.

## What I changed (this round)
1. **Smooth screen transitions (fixes the "too rushed" feel).**
   Navigation now uses a gentle cross-fade + slight rise/scale (`res/anim/page_enter.xml`,
   `page_exit.xml`) instead of an instant jump. ~420 ms in, 300 ms out.
2. **OpenCV Plant Health Lab — now real (your assignment requires OpenCV).**
   The Lab was a stub. It now runs an actual OpenCV pipeline:
   Bitmap → HSV → green mask (`Core.inRange`) → `countNonZero`, reported as a health %
   of the leaf, with a highlight overlay, a happy/sad face, a health bar, and a spoken result.
   - Reach it from the **LAB badge on Page 2** (Farm Arrival).
   - Scan the 3 built-in sample leaves (🌿 healthy, 🍂 yellow, 🥀 dry) or **🖼️ pick your own PNG/JPG**.
   - OpenCV re-enabled (`org.opencv:opencv:4.13.0`).
   - The native load is **guarded** (try/catch): if the library can't load on a
     16 KB-page emulator it shows a friendly message instead of crashing the app.

## Run it
1. **File ▸ Sync Project with Gradle Files** (required — the build file changed; it will
   download OpenCV 4.13.0).
2. Press **Run ▶**.
3. If the Lab says the scanner is unavailable, that's the 16 KB-page emulator issue —
   create/use an **API 34** emulator (4 KB pages) and OpenCV works there. The rest of the
   app runs on any emulator.

## Quick test checklist
- [ ] Pages fade smoothly from one to the next (not abrupt).
- [ ] Narration speaks on each page and stops when you move on.
- [ ] Page 2: tap the LAB badge → Lab opens; **Back** returns.
- [ ] Lab: tap a sample leaf → SCAN → green highlight + health % + voice; healthy leaf
      scores high, dry leaf low; pick-your-own photo works.
- [ ] Page 7 planting and Page 8 life-cycle play through; Page 9 quiz; Page 10 finish + replay.

## Note on testing
I verified statically (all references resolve, files are structurally sound, logic reviewed
screen by screen) but I can't execute the emulator from here — please run the checklist and
tell me anything that looks off and I'll fix it.
