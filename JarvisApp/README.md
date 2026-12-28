# Jarvis – Android App

Screen lock hone par bhi "Jarvis" naam sunta hai, bolte hi apps kholta hai, aur bolkar jawab deta hai.

## Kya kya karta hai
| Boliye | Kaam |
|---|---|
| Jarvis, time kya hai / aaj kya date hai | Time, date |
| Jarvis, YouTube kholo / WhatsApp open karo | Phone ki koi bhi app **apne aap** khulti hai |
| Jarvis, arijit songs chalao / play kesariya | YouTube par gaana |
| Jarvis, cricket score search karo | Google search |
| Jarvis, torch on karo / torch band karo | Flashlight |
| Jarvis, awaaz badhao / awaaz kam karo | Volume |
| Jarvis, battery kitni hai | Battery |
| Jarvis, 25 into 4 plus 10 | Calculator |
| Jarvis, note doodh lana hai / notes padho | Notes |
| Jarvis, call father / Rahul ko call karo | Contact ke naam se call (pehle "haan/nahi" poochta hai) |
| Jarvis, call 98765 43210 (ya digit bolkar) | Seedha number par call |
| Jarvis, torch / flashlight / phone light / batti on karo | Torch (bahut saare naam) |
| Jarvis, SOS / bachao | Alarm + 10 sec baad contacts ko location SMS + 112 dial pad. "cancel SOS" se rokna |
| Jarvis, emergency contact add karo 98765 43210 | SOS ke liye contact (5 tak) |
| Jarvis, scam check karo ... | Message scam jaisa hai ya nahi |
| Jarvis, so jao | Sunna band |
| Jarvis, (koi bhi sawaal) | Gemini AI jawab (internet chahiye) |

Sirf "Jarvis" bolkar rukoge to wo "Ji Sir?" bolega, phir 8 second me apni baat bolo.

---

## APK kaise banaye

### Tareeka A — Bina computer ke (GitHub, free)
1. github.com par free account banao.
2. Naya repository banao (**+** → New repository), naam `jarvis`, **Create**.
3. **uploading an existing file** par click karke is folder ki **saari files aur folders** upload karo
   (phone par Chrome me ⋮ → **Desktop site** on karna padega). `.github` folder bhi zaroor upload ho.
4. Upar **Actions** tab kholo → "Jarvis APK banao" → 3-5 minute ruko, hara ✓ aayega.
5. Us run par click karo → neeche **Artifacts** me **Jarvis-APK** download karo → zip kholo → `app-debug.apk`.

### Tareeka B — Computer par Android Studio
1. developer.android.com/studio se Android Studio install karo.
2. **Open** → ye `JarvisApp` folder chuno. Pehli baar kuch downloads honge, ruko.
3. Menu: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. APK yahan milegi: `app/build/outputs/apk/debug/app-debug.apk`

---

## Phone me install aur setup
1. APK phone me kholo. "Unknown apps" ki permission maange to **Allow** karo
   (ye app Play Store se nahi hai, isliye Android poochhta hai).
2. Jarvis app kholo → mic aur notification ki permission **Allow**.
3. **"1. Apps kholne ki permission do"** dabao → Jarvis ke aage switch **on** karo.
   (Iske bina background se apps nahi khulengi.)
4. **"2. Battery saver se bachao"** dabao → Jarvis ko **Don't optimize / Unrestricted** karo.
   (Iske bina kuch phones Jarvis ko band kar dete hain.)
5. Online jawab ke liye: aistudio.google.com se free **Gemini API key** lo, app me daal kar **Save**.
6. **Jarvis chalu karo** dabao. Notification aayega "Jarvis sun raha hai" — ab app band kar sakte ho.

## Zaroori baatein
- Background me sunne ke liye Android ek notification hamesha dikhata hai. Ye niyam hai, hataaya nahi ja sakta.
- Lagataar sunne se battery thodi zyada khatam hogi.
- Kuch phones (Xiaomi, Vivo, Oppo, Realme) apps ko zyada band karte hain. Wahan Settings → Apps → Jarvis →
  **Autostart on** aur Battery **No restrictions** karo.
- **Do mode:** (1) "Jarvis" naam mode — ek chhota offline model (~40 MB, pehli baar download) bina beep ke
  sirf naam sunta hai; naam ke baad hi Google mic ek baar khulta hai. (2) Button mode — mic bilkul band,
  notification ya app me "🎤 Bolo" dabane par hi khulta hai. App me checkbox se badlo.
- Naam mode me Android ka hara mic-dot dikhta rahega — phone tabhi naam sun sakta hai jab mic sun raha ho.
- **Privacy:** awaaz Google ki speech service pehchanti hai. App me
  "Awaaz phone par hi pehchano" on karo to awaaz phone se bahar nahi jaati (Google app me offline language
  pack chahiye). "Jarvis" naam ke bina wali baatein app na save karta hai, na kahin bhejta hai.
  Sawaal Gemini (Google) ko tabhi jaata hai jab wo phone ka command nahi hota. Notes sirf phone me rehte hain.
- Password, OTP ya bank ki jaankari Jarvis ke saamne mat bolo.

## Code
- `Parse.java` – baat samajhna (naam, app ka naam, hisaab)
- `Brain.java` – commands aur Gemini
- `JarvisService.java` – background me sunna aur bolna
- `MainActivity.java` – app ki screen
