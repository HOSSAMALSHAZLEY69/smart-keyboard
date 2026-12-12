# كيبورد حسام الذكي / Hossam Smart Keyboard

كيبورد أندرويد مكتوب بـ Kotlin، عربي وإنجليزي، بيشتغل من غير نت، وفيه حافظة مشفّرة ومساعد Gemini بمفتاحك أنت.

An Android keyboard (IME) written in Kotlin: Arabic and English layouts, an encrypted clipboard history, snippets, voice typing, and a Gemini assistant that runs on your own API key. It works offline; the network is used only when you ask the assistant something.

---

## المميزات / Features

- **لوحة عربية زي Gboard**: صف أرقام فوق الحروف، الحروف موزّعة على ٣ صفوف، مسح في آخر الصف التاني، وصف تحت فيه (رموز / فاصلة / تغيير لغة / مسافة / نقطة / إدخال).
- **Arabic layout shaped like Gboard**: number row on top, letters in three rows, delete at the end of the second row, and a bottom row of symbols / comma / globe / space / dot / enter.
- **إنجليزي QWERTY** مع Shift.
- **حافظة (Clipboard)**: بتسجّل كل نص بتنسخه، بتتشفر على الجهاز، بتتمسح بعد ٢٤ ساعة (قابل للتغيير)، والمثبّت بيفضل. مش بتسجّل حاجة وقت ما بتكتب في خانة باسورد.
- **Encrypted clipboard history** with pin, delete and clear, pruned after a retention window you choose, and it never captures text while a password field is focused.
- **سنِبتس (Snippets)**: نصوص بتحفظها وتلزقها بضغطة، متشفّرة زي الحافظة.
- **مساعد Gemini**: ترجمة، إعادة صياغة، تلخيص، ورد سريع على النص اللي في الخانة، أو سؤال حر. بيستخدم مفتاحك من Google AI Studio. مفيش أي حاجة بتتبعت غير لما تضغط زرار.
- **Voice typing** through the device speech recogniser (microphone permission needed).
- **Haptics and key sound** toggles, number row toggle.
- **نسخة احتياطية**: تصدير واستيراد JSON للإعدادات والسنِبتس والحافظة (من غير مفتاح الـAPI).

## المتطلبات / Requirements

- JDK 17
- Android SDK with **platform 34** and **build-tools 34.0.0**
- Gradle 8.7 (the wrapper is included)

## البناء / Build

```bash
git clone <this repo>
cd hossam-smart-keyboard
# Android Studio: just open the folder. From the command line:
echo "sdk.dir=/path/to/Android/sdk" > local.properties
./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/app-debug.apk`.

Install it on a phone, open **Smart Keyboard**, then:

1. فعّل الكيبورد من إعدادات النظام.
2. اختاره ككيبورد.
3. اسمح بالميكروفون لو عايز تكتب بالصوت.

## مفتاح Gemini / Your own Gemini key

1. اعمل مفتاح من [Google AI Studio](https://aistudio.google.com/apikey).
2. افتح إعدادات التطبيق (من شاشة البداية أو بضغطة طويلة على شريط الأدوات في الكيبورد).
3. الصق المفتاح في خانة `Gemini API key` واضغط «احفظ المفتاح».
4. اضغط «هات الموديلات المتاحة» واختار موديل من اللي ظهر.

The key is stored in the app's private preferences on the device. It is sent only to `generativelanguage.googleapis.com`, only with requests you start from the assistant panel. If no model is chosen, the app asks the API for the models your key can use and picks the first one, so a retired model name does not break it.

## الخصوصية / Privacy

- الكيبورد نفسه بيشتغل أوفلاين.
- الحافظة والسنِبتس متشفّرين بـ AES-GCM بمفتاح في Android Keystore (مش بيتخزن في الكود).
- مفيش تحليلات ولا تتبّع ولا أي إرسال لمطوّر التطبيق.
- وقت ما بتبقى في خانة باسورد، الكيبورد مش بيسجّل الحافظة.

## هيكل المشروع / Project layout

```
app/src/main/java/com/hossamalshazly/smartkeyboard/
  SmartKeyboardService.kt   # الـIME: اللوحة، الضغطات، شريط الأدوات، الحافظة
  Layouts.kt                # توزيع الحروف عربي/إنجليزي
  PanelView.kt              # لوحة الحافظة والسنِبتس والمساعد
  ClipStore.kt              # الحافظة المشفّرة
  SnippetStore.kt           # السنِبتس المشفّرة
  Crypto.kt                 # AES-GCM + Android Keystore
  GeminiClient.kt           # نداءات Gemini (HttpURLConnection فقط)
  VoiceInput.kt             # الكتابة بالصوت
  SettingsActivity.kt       # الإعدادات والنسخة الاحتياطية
  SetupActivity.kt          # شاشة البداية والتفعيل
  Prefs.kt                  # كل الإعدادات على الجهاز
```

## ملاحظات / Notes

- المشروع مش فيه أي keystore ولا مفتاح API. بناء `release` بيستخدم مفتاح الـdebug المحلي عشان يشتغل من أول مرة؛ غيّره قبل النشر على Google Play.
- مفيش مكتبات خارجية غير Kotlin stdlib، فالبناء سريع ومفيش تعارض نسخ.
- البناء اتأكد منه بـ `assembleDebug` (طلع APK شغال). التطبيق ما اتجربش على جهاز حقيقي جوّه إعداد الريبو ده.
- الريبو مفيهوش ملف رخصة لحد ما تحدد إنت عايز إيه (MIT أو Apache-2.0 أو غيره).

The build is verified with `./gradlew :app:assembleDebug`, which produces an installable APK. The app itself has not been run on a physical device as part of setting up this repository.
