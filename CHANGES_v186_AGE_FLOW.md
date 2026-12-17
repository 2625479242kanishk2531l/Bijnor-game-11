# v186 - New-player flow: jo video mein tha par v185 mein chhoot gaya tha

Video (Free Fire onboarding) ko frame-by-frame aapke code se milaya. v185 mein ye problems thi, sab fix:

1. **AGE VERIFICATION poora gayab tha.** Aapne "last mein age select" bola tha; v185 ne ise "experience select" samajh liya aur age wali screen banayi hi nahi.
   Ab experience (Beginner / Experienced / Veteran) ke baad: **TWO-STEP AGE VERIFICATION** - "Below 18" / "18 or above".
   - Jawab phone par save hota hai (Store.ageGroup: adult / minor).
   - **Below 18** = saari AdMob requests "under age of consent" tag + content rating T ke saath. **18+** = koi limit nahi.
   - Naye player ke ads age batane ke BAAD hi start hote hain (pehle app khulte hi ad load ho jata tha).
   - Privacy policy (Legal.kt, PRIVACY_POLICY.md, docs/privacy-policy.html) mein ye line add ki.
2. **Closing screen gayab thi.** Video mein START ke baad key-art + character ki aakhri line aati hai. Ab: lobby ki Bijnor picture (poori screen, 4 kone fit) + "Now, let's conquer Bijnor together!" (typewriter), phir age screen (blur background).
3. **Random character.** Naye player ko SURVIVOR ya KANISHK mein se koi ek random milta hai: wahi greet karta hai (guide ka naam bhi wahi) aur wahi uska character ban jata hai. Choice loading screen se PEHLE hoti hai, isliye 3D model pehle se loaded rehta hai. Lobby mein CHARACTER se badal sakta hai (dono free).
4. **Nickname dice button.** Video mein name box ke andar dice hai jo random naam deta hai (jaise Bijnori4821). Ab hai.
5. **Nickname safety.** Emoji / invisible / control characters band (game font draw nahi kar pata). Hindi + English + digits + symbols chalte hain. Sirf symbols wala naam reject.
6. **Lobby music** ab welcome ke time se chalti hai (pehle poori onboarding silent thi); lobby ka tap-click sound welcome ke time band rehta hai (double sound nahi aata).
7. **Memory:** WelcomeView start_screen.jpg ko poora decode karke sirf 64x36 blur ke liye rakhta tha - ab 1/8 size decode, bada bitmap nahi rakhta.

Files: WelcomeView.kt (bada change), MainActivity.kt, Account.kt (Store.ageGroup), AdManager.kt (setMinor), Legal.kt + privacy docs.

Dhyan:
- Compile yahan nahi hua - build error aaye to bhej do.
- "Below 18" ko maine under-age-of-consent + rating T maana hai (child-directed nahi). Play Console Data safety / Families policy ke hisaab se aap chaho to AdManager.setMinor mein TAG_FOR_CHILD_DIRECTED_TREATMENT bhi laga sakte ho.
- versionCode / versionName maine nahi badla (Play upload counter aapka hai).

# v187 - TAP TO BEGIN har baar
- Jis player ki ID ban chuki hai, uska flow ab: **intro animation -> loading -> TAP TO BEGIN -> lobby** (pehle seedha lobby khulta tha).
- Tap par key-art dheere se hat'ta hai aur neeche lobby khul jati hai (naam / ID / experience / age dobara nahi puchhe jate).
- Naya player: intro -> loading -> TAP TO BEGIN -> welcome flow (naam, ID, experience, closing, age) -> lobby, jaisa v186 mein.
- Fix: TAP TO BEGIN screen par app background se wapas aane par peeche ka 3D lobby scene bekaar mein chalne lagta tha; ab wo tab tak so'ta rehta hai.
