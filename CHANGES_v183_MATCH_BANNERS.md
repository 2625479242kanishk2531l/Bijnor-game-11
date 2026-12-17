# v183 - Match ke andar 5 min / 10 min wale banner ads

- Round ki ghadi tab shuru hoti hai jab 30 s pre-match ke baad asli round (aeroplane) start hota hai. Pre-match, loading aur pause mein ghadi nahi chalti.
- 5:00 poore hote hi pehla banner (AdConfig.BANNER_5MIN_ID = ca-app-pub-3388533105115283/4870478759), sirf 4 second ke liye, screen ke top-centre mein.
- 10:00 poore hote hi doosra banner (AdConfig.BANNER_10MIN_ID = ca-app-pub-3388533105115283/7464998296), wahi 4 second.
- Banner pehle load hota hai, load hote hi dikhta hai (kuch sec delay ho sakta hai), 4 sec baad apne aap hat jata hai. Ad load na ho to kuch nahi dikhta, game nahi rukta.
- Har naye match mein ye system apne aap dobara chalta hai. Match 5 min se pehle khatam ho to banner nahi aata. Match khatam / result / lobby par banner turant hat jata hai.
- Baaki kahin in-match banner nahi aata. Lobby banner pehle jaisa hi hai.
- Files: AdManager.kt (showMatchBanner / hideMatchBanner), GameRenderer.kt (adClock 300 s / 600 s), GameScreen.kt, MainActivity.kt.
- Dhyan: nayi ad units ko 1 ghanta lag sakta hai. Apne ads par click mat karna.
- Compile yahan nahi hua - build error aaye to bhej do.
