# v188 - NEW PLAYER: first mission (training) after the age answer
Flow for a NEW player: intro -> loading -> TAP TO BEGIN -> welcome (name, ID, experience, age) -> **Loading (Bijnor)...** -> open ground on the Bijnor map -> mission -> lobby.
Returning player (ID exists): intro -> loading -> TAP TO BEGIN -> lobby (unchanged from v187).

1. After the age screen the loading screen shows "Loading (Bijnor)..." with a real bar (map + 3D load), no plane, no 30 s pre-match.
2. The player is put on a flat, empty piece of the real map (found by code: no wall / tree / rock / water, 30 m free in front).
3. INFORMATION panel (world stands still): "This game is set in a virtual world and not based on the real world. Don't worry if you're eliminated, respawn awaits. Good luck and have fun!" - tap to close.
4. Banner "Let's do a little warm-up first!" -> "Eliminate all enemies 0/2". Two training enemies stand 20 / 26 m ahead with red ENEMY tags. FIRE button pulses.
5. **One hit = eliminated at once** (no knock-down, no finishing). They never shoot. Body, head and fists all kill.
6. Enemies drop their loot crate -> banner "Pick up the loot dropped by enemies", yellow arrows over the crates -> first item taken = "TRAINING COMPLETE" card with GO TO LOBBY.
7. Lobby opens, START / STORE work as usual. No zone, no XP / coins, no ads during the training.
8. Sounds: only the game's own (tap, alert, pickup, its guns / hit / steps). Nothing from the video.

Files: GameRenderer.kt (startTutorial, findOpenArea, tags, instant kill), Bots.kt (Bot.frozen), GameScreen.kt (tutorial HUD + panels), MainActivity.kt (flow).
Not compiled here - if the build shows an error, send it.

## v188b - audit fixes
- Closing the app during the training no longer skips it: the mission stays "pending" (Store.tutorialPending) until GO TO LOBBY is tapped; the next TAP TO BEGIN starts it again. Old players are not affected.
- Safe zone was left at radius 0 in the training (mini-map ring / bots): now a huge circle around the player, no zone damage.
- The search for open ground is cached and cheaper (it ran on the UI thread).
- Loading retry button is reset after the map is ready; the second "Training complete!" banner is hidden under the COMPLETE card.

## v189 - AI GIRL VOICE in the training
- New GuideVoice.kt: the phone's own text-to-speech reads the mission lines in a girl voice (female voice picked when the phone has one, pitch 1.25). No audio is copied from the video.
- Lines: "Let's do a little warm-up first!" / "Eliminate all the enemies!" / "One down. One more to go!" / "Well done! Now pick up the loot dropped by the enemies." / "Training complete! You are ready for the Bijnor battlefield. Good luck and have fun!"
- Follows Settings > SOUND (muted = silent). Stops when the app goes to background or the training ends. A phone without a TTS engine just stays silent.
