# Nightmare Night (Fabric 1.21.11)

Custom mobs, models, sounds and a full-moon event. **Install the jar on the server AND on your client**
(the custom mobs need the client to render them). Assets are inside the jar, no separate resource pack needed.

## The event
- A chance each in-game dusk (default 25%, `/nightmare chance 40`, or `/nightmare random off`) opens a chat vote with
  clickable [ACCEPT] / [IGNORE] buttons (or `/nightmareAccept`, `/nightmareIgnore`), live `Accept 0/N | Ignore 0/N`.
- Accepted: time jumps to a full-moon midnight, sleeping is blocked, two wheels spin on every screen
  (saviour, then nightmare). The nightmare wheel has an ALL NIGHTMARES slice = special wave (10 nightmares vs 1
  saviour, everybody buffed).
- **Site:** the game searches the world for a safe, flat, dry spot in a taiga / spruce biome far from player crowds
  (fallback: any safe biome). Everybody is teleported to the saviour there, and **sent back to their exact original
  spot** when it ends (offline players are sent home when they join; survives restarts).
- Every nightmare and saviour has **3 abilities** (action bar shows what they cast).
- Fourth-wall glitches talk to the real player (name, real clock, fake leave/join, fake advancement...).
- Each player's first killing blow is refused ("saviour's mercy", `mercyRevives` in config).

## Roster
Nightmares: Teke Teke, Kuchisake-onna, Skinwalker, Jersey Devil, Doppelgänger, Black Shuck, Wendigo, Slender Man,
La Llorona, Baba Yaga, Banshee, Krampus, Headless Horseman, Nuckelavee, Mothman (+ Shade minion).
Saviours: El Silbón, Kitsune, Domovoi, Shisa, Garuda, Valkyrie, Anubis, Qilin.
Summon any for model testing: `/summon nightmarenight:el_silbon`

## Commands (gamemaster)
`/nightmare vote | start | special | stop | status | site | random <on|off> | chance <0-100> | specialchance <0-100> | teleport <on|off>`

Config: `config/nightmarenight.json`. Leftovers: `/kill @e[tag=nightmare_night]`

## Editing models and sounds
- `python3 tools/gen_models.py` rebuilds every model spec + texture (edit the creature functions).
- `python3 tools/gen_sounds.py` rebuilds all sounds. Or drop your own .ogg files over the generated ones.

## Build
Push to GitHub: Actions builds the jar (artifact `nightmare-night-jar`). Tag `v0.2.0` for a Release.

## Lite repo (under 100 files)
Textures, model specs and sounds are **not committed**. GitHub Actions generates them from `tools/gen_models.py`
and `tools/gen_sounds.py` right before building, so the jar still contains everything.
To run the same thing locally: `pip install numpy scipy pillow`, install ffmpeg, then run both scripts.
To use your own hand-made textures/sounds, remove `src/main/resources/assets/` from `.gitignore`,
generate once, edit the files, and commit them.
