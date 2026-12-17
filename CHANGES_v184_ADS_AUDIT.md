# v184 - Ads audit: 2X COINS + match banners, fixes

Maine v182 (2X COINS) aur v183 (5/10 min banner) dobara check kiye. Ye problems nikli, sab fix:

1. **Banner HUD ke upar aa raha tha** - top-centre mein match ALIVE/KILLS pill aur zone timer hain (~62 dp tak); banner unhe dhak deta. Ab banner unke neeche (68 dp) lagta hai, aur 4 sec baad hat jata hai.
2. **2X coins sirf ad band hone par milte the** - agar player ne poora ad dekha par ad khulte waqt app kill/crash ho jaye to coins chale jate. Ab coins usi pal save hote hain jab video poora dekha gaya (reward earn hua), sirf ek baar.
3. **Match history mein coins double nahi dikhte the** - ab profile ki history mein is match ki line mein bhi 2X coins dikhte hain.
4. **Privacy policy purani thi** - Legal.kt, PRIVACY_POLICY.md, docs/privacy-policy.html mein ab likha hai: lobby banner + 2X rewarded video + match ke andar 5/10 min wale chhote banner. (Play Store policy ke liye ye sahi hona zaroori hai.)
5. **Banner leftover** - naya match shuru hone par aur app band hone par (onDestroy) bhi in-match banner saaf hota hai (pehle sirf match khatam / result par).

Dhyan:
- Play Console ka Data safety form bhi check kar lena: ads dikhane ke liye "device or other IDs" (advertising ID) wala jawab AdMob ke hisaab se hona chahiye.
- Compile yahan nahi hua - build error aaye to bhej do.
