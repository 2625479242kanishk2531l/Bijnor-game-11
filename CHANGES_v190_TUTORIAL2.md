# v190 - Training ka baaki hissa (video ke hisaab se), aapke game ke liye
Flow (naya player): ... INFORMATION panel -> 2 dushman (direct kill) -> loot -> RELOAD -> indicated spot -> 2 door ke dushman (scope) -> 4 dushman -> MED KIT -> **WINNER scene** -> "Fully warmed up! Head to Bijnor now." + CONTINUE (15s) -> lobby.

1. **Loot:** pehla dushman VSK-94 (KHALI magazine) + ammo girata hai, doosra ammo. Gun uthate hi 2X scope apne aap lag jata hai aur sniper ammo mil jata hai. Loot list peele frame mein chamakti hai: "Tap the gun to pick it up".
2. **Reload:** RELOAD button par ring + "Tap to reload your gun". Magazine bharte hi agla step.
3. **Head to the indicated spot:** zameen par peela ring, upar bouncing marker, aur player se ring tak peele chevron ka raasta. Spot = jahan se training shuru hui thi.
4. **Door ke 2 dushman:** spot par pahunchte hi 2 dushman door (25-54 m) us disha mein aate hain jahan nazar saaf ho (code khud dhundhta hai). "Slide to aim" (FIRE ke aaspaas chevron) + AIM button par "Tap to scope in for a clearer view". Dushman ke upar red "Enemy" tag.
5. **4 dushman (0/4):** "Eliminate enemies and be the WINNER". Dushman asli goli nahi chalate, par thodi-thodi der mein player ko "hit" karte hain (red flash + hurt/whiz awaaz). HP kabhi 70 se neeche nahi jata (training haar nahi sakti).
6. **Med Kit:** 4 dushman khatam -> "SUPPLY FOUND: MED KIT", HP kam, MEDKIT slot par ring + "Tap to use a Med Kit". Heal poora hote hi jeet.
7. **WINNER:** wahi scene jo match jeetne par aata hai (camera, WINNER ! band, fireworks, win sound). Bas XP / coins / result screen nahi. BACK ki jagah "Fully warmed up! Head to Bijnor now." + CONTINUE (15s) -> lobby.
8. **Har dushman direct kill** (knock-down nahi) - body, head, fists, sab. Sirf aapke game ki awaazein; video ki koi awaaz copy nahi.
9. Girl voice (GuideVoice) ab har stage ki line bolti hai.
10. Safety: agar kisi wave ke dushman 150 s mein khatam na hon (jaise kahin atak gaye) to training apne aap aage badh jati hai.

Gloo wall video mein hai par aapke game mein nahi, isliye nahi li.

Files: GameRenderer.kt (stages, spawn, tutDrop, endTutorial), GameScreen.kt (HUD hints, WINNER + CONTINUE).
Dhyan: compile yahan nahi hua (Android SDK nahi) - build error aaye to bhej do.
