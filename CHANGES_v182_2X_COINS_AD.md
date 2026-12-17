# v182 - Result screen: 2X COINS (rewarded ad)

- Match khatam hone ke baad result screen par BACK ke bagal mein (left side) naya gold button: **2X COINS / WATCH AD +N COINS**.
- Button dabane par rewarded video chalta hai (skip nahi hota). Jab tak video khatam hoke close button/back option khud na aaye, player ko poora ad dekhna padta hai.
- Coins sirf tab double hote hain jab reward earn hua (ad poora dekha). Beech mein close kiya to coins nahi milte.
- Milne par match ke coins ek baar aur account mein jodte hain (2X) aur result screen par "+N COINS (2X)" dikhta hai, button "2X COINS ADDED" ho jata hai (ek match mein ek hi baar).
- Ad load na ho to button grey "AD LOADING..." dikhata hai. Match mein 0 coins mile to button nahi dikhta.
- Naya AdMob rewarded ad unit: AdConfig.REWARDED_2X_ID = ca-app-pub-3388533105115283/9384438830 (App ID wahi: ca-app-pub-3388533105115283~2208073236, manifest mein pehle se hai).
- Files: AdManager.kt (loadRewarded2x / showRewarded2x), ResultView.kt (button + touch), MainActivity.kt (watchDoubleCoins).
- Dhyan: nayi ad unit ko 1 ghanta lag sakta hai ads aane mein. Apne ads par click mat karna.
- Compile yahan nahi hua - build error aaye to bhej do.
