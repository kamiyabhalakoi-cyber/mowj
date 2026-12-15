# مَوج — Mowj

**Liquid-glass VPN client for Android + its backend.**
RTL-first Persian UI, animated wave/glass design language, Kotlin + Jetpack Compose on the phone, Ktor on the server.

> این پروژه یک کلاینت و بک‌اند «دمو/اسکلت» است. تونل واقعی WireGuard در این نسخه پیاده‌سازی نشده؛
> لایهٔ نشست، سرورها، مصرف و پایش ترافیک کامل و قابل‌تست است.

---

## ساختار مخزن

```
mowj/
├── app/                     ← اپ اندروید (Kotlin + Jetpack Compose)
│   ├── src/main/java/app/mowj/
│   │   ├── MainActivity.kt
│   │   ├── ui/
│   │   │   ├── MowjScreen.kt        صفحهٔ اصلی، هدر، کارت سرور، نوار پایین
│   │   │   ├── MowjViewModel.kt      ماشین حالت اتصال + StateFlow
│   │   │   ├── Icons.kt             آیکون‌های وکتور دست‌ساز
│   │   │   ├── components/
│   │   │   │   ├── Backdrop.kt      اورب مایع + بلاب‌های متحرک
│   │   │   │   ├── Glass.kt         سطوح شیشه‌ای + لبهٔ موج‌دار
│   │   │   │   └── Waveform.kt      نمودار موج سه‌لایه
│   │   │   └── theme/               پالت روشن/تیره + ۵ رنگ شاد
│   │   └── data/                    مدل‌ها + کلاینت Ktor
│   └── src/test/                    تست‌های واحد منطق UI
├── server/                  ← بک‌اند Ktor
│   └── src/main/kotlin/app/mowj/server/
│       ├── Application.kt           نصب پلاگین‌ها (CORS، RateLimit، Compression)
│       ├── Model.kt                 DTOها + انبار درون‌حافظه‌ای
│       └── Routing.kt               مسیرهای REST
└── .github/workflows/       ← CI: تست + بیلد APK + ساخت ریلیز
```

## اجرای بک‌اند

```bash
cd server
./gradlew run            # http://127.0.0.1:8080
```

یا ساخت JAR تک‌فایل:

```bash
cd server
./gradlew fatJar
java -jar build/libs/mowj-server-1.0.0-all.jar
```

### مسیرهای API

| متد | مسیر | توضیح |
|---|---|---|
| GET | `/health` | وضعیت سرویس، نسخه، آپ‌تایم |
| GET | `/api/v1/servers` | فهرست سرورها با پینگ/بارِ لرزان |
| GET | `/api/v1/servers/{id}` | یک سرور |
| POST | `/api/v1/session` | ساخت نشست + کانفیگ تونل |
| GET | `/api/v1/session/{id}` | خواندن نشست |
| POST | `/api/v1/traffic` | ثبت مصرف؛ پاسخ سهمیه |
| GET | `/api/v1/usage?deviceId=` | مصرف امروز |

نمونه:

```bash
curl -s localhost:8080/health
curl -s localhost:8080/api/v1/servers | jq '.servers[] | {id, city, latencyMs}'
curl -s -X POST localhost:8080/api/v1/session \
  -H 'Content-Type: application/json' \
  -d '{"serverId":"de-fra-1","deviceId":"pixel-1","clientVersion":"1.0.0"}'
```

## ساخت اپ اندروید

```bash
# دیباگ
./gradlew :app:assembleDebug
# ریلیز (نیازمند keystore.properties — پایین را ببینید)
./gradlew :app:assembleRelease
# تست منطق UI
./gradlew :app:testDebugUnitTest
```

خروجی: `app/build/outputs/apk/debug/app-debug.apk`

### امضای ریلیز

`keystore.properties` را در ریشه بسازید (در `.gitignore` است):

```properties
storeFile=keystore.jks
storePassword=***
keyAlias=mowj
keyPassword=***
```

بدون این فایل، بیلد `release` بدون امضا ساخته می‌شود و CI نسخهٔ debug را منتشر می‌کند.

## طراحی

| ویژگی | پیاده‌سازی |
|---|---|
| شیشهٔ مایع | گرادیان‌های شیشه‌ای + سایهٔ رنگی در `GlassSurface` |
| دکمه‌های موج‌دار | مسیر سینوسی بسته در `WavyEdge`؛ روی فشار صاف می‌شود و با فنر برمی‌گردد |
| اورب زنده | گرادیان شعاعی + هایلایت + حلقهٔ چرخان؛ سرعت حلقه تابع وضعیت اتصال |
| موج ترافیک | سه لایهٔ سینوسی با پاکت نرم‌شده در لبه‌ها |
| تم روشن/تیره | پالت‌های `LightPalette` / `DarkPalette` |
| رنگ شاد | ۵ پرسِت (فیروزه‌ای، لیمویی، انبه، سرخابی، آبی) با چرخش hue |
| راست‌به‌چپ | `supportsRtl` + چیدمان RTL کامل + فونت Vazirmatn |

## مجوز

MIT — فایل [LICENSE](LICENSE) را ببینید.
