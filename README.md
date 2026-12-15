# مَوج — Mowj

**کلاینت VPN اندروید با هستهٔ واقعی Xray + بک‌اند Ktor.**
رابط فارسی و راست‌به‌چپ، طراحی شیشهٔ مایع و موج‌دار، Kotlin + Jetpack Compose روی گوشی، Ktor روی سرور.

> نسخهٔ ۱.۱.۰: مدیریت کانفیگ واقعی و تانل واقعی اضافه شد. کانفیگ‌های
> `vless` / `vmess` / `trojan` / `shadowsocks` را می‌پذیرد و با هستهٔ
> **Xray v26.11.9** (از طریق [libXray](https://github.com/XTLS/libXray)) تانل می‌زند.

---

## قابلیت‌ها

### مدیریت کانفیگ
- افزودن لینک تکی یا چسباندن یک بلوک کامل (لینک‌های چندخطی، یا متن base64)
- افزودن **لینک اشتراک (subscription)** و تازه‌سازی با یک لمس
- خواندن هدر `subscription-userinfo` برای نمایش مصرف و انقضا
- حذف کانفیگ و حذف کل اشتراک همراه با نودهایش
- انتخاب نود فعال؛ ذخیره‌سازی پایدار در `filesDir/profiles.json`
- دیپ‌لینک: با زدن `vless://`، `vmess://`، `trojan://`، `ss://` در هر اپ دیگری، مَوج باز می‌شود

### پروتکل‌ها و ترنسپورت‌ها

| پروتکل | ترنسپورت | امنیت |
|---|---|---|
| VLESS | tcp، ws، grpc، httpupgrade، xhttp | none / TLS / **Reality** |
| VMess | tcp، ws، grpc، httpupgrade | none / TLS |
| Trojan | tcp، ws، grpc | TLS |
| Shadowsocks | tcp | — |
| SOCKS5 / HTTP | — | — |

Reality با `pbk` (publicKey)، `sid` (shortId)، `fp` (fingerprint)، `sni` و `flow=xtls-rprx-vision` پشتیبانی می‌شود.

### تانل
- هستهٔ Xray از طریق **inbound بومی `tun`**؛ فایل‌دسکریپتور از `VpnService` با کلید `xray.tun.fd` به هسته داده می‌شود
- بدون tun2socks — Xray خودش پشتهٔ TCP/IP دارد (TCP/UDP، IPv4/IPv6، ICMP-echo)
- سه حالت مسیر عبور:
  - **همه از تانل** — کل ترافیک پروکسی می‌شود
  - **قانون‌مند** — تبلیغات بلاک، بقیه از تانل
  - **همه مستقیم** — تانل فقط بالا می‌ماند، ترافیک عبور نمی‌کند
- **رد شدن تانل برای ایران**: `domain:ir`، `geosite:category-ir`، `geoip:ir`، `geosite:private`
- بای‌پس per-app (اپ‌های انتخاب‌شده کلاً بیرون از VPN)
- خود اپ از تانل خارج می‌شود تا حلقهٔ مسیر رخ ندهد
- نوتیفیکیشن foreground با دکمهٔ قطع

## ساختار مخزن

```
mowj/
├── app/                     ← اپ اندروید (Kotlin + Jetpack Compose)
│   ├── libs/libXray.aar     ← هستهٔ Xray (libgojni.so برای ۴ ABI)
│   └── src/main/java/app/mowj/
│       ├── MainActivity.kt          ورودی، دیپ‌لینک، رضایت VPN
│       ├── config/
│       │   ├── Profile.kt           مدل نود + پارسر لینک اشتراک
│       │   ├── XrayConfig.kt        تولید JSON هسته (socks و tun)
│       │   ├── ProfileStore.kt      ذخیره‌سازی نودها و اشتراک‌ها
│       │   └── SubscriptionFetcher.kt  دریافت سابسکریپشن + سهمیه
│       ├── vpn/MowjVpnService.kt    VpnService + اجرای هسته
│       └── ui/                      صفحهٔ اصلی، شیت کانفیگ، پالت، کامپوزبل‌ها
├── server/                  ← بک‌اند Ktor
│   └── src/main/kotlin/app/mowj/server/
│       ├── Application.kt           نصب پلاگین‌ها (CORS، RateLimit، Compression)
│       ├── Model.kt                 DTOها + انبار درون‌حافظه‌ای
│       └── Routing.kt               مسیرهای REST
└── dist/                    ← خروجی ریلیز (APK + SHA256SUMS)
```

## ساخت اپ اندروید

نیازمندی: JDK 17، Android SDK با platform-34 و build-tools 34.0.0.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk

./gradlew :app:testDebugUnitTest    # ۲۱ تست
./gradlew :app:assembleDebug        # چهار APK جدا برای هر ABI + universal
./gradlew :app:assembleRelease      # نیازمند keystore.properties
```

خروجی در `app/build/outputs/apk/`؛ به‌دلیل حجم هسته (۳۴MB برای هر ABI) APK به‌صورت
`arm64-v8a`، `armeabi-v7a`، `x86_64` و `universal` تقسیم شده است.

### اعتبارسنجی کانفیگ‌های تولیدی

تست `DumpConfigsForXrayTest` کانفیگ‌های واقعی (socks و tun) را در `app/build/xray-dump/`
می‌نویسد و با باینری رسمی Xray بررسی می‌شوند:

```bash
for f in app/build/xray-dump/*.json; do
  xray run -test -c "$f"
done
```

هر ۱۲ کانفیگ (شامل ۵ کانفیگ `tun` که سرویس واقعاً به هسته می‌دهد) پاسخ `Configuration OK.` می‌دهند.

### امضای ریلیز

`keystore.properties` را در ریشه بسازید (در `.gitignore` است):

```properties
storeFile=keystore.jks
storePassword=***
keyAlias=mowj
keyPassword=***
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
  -d '{"serverId":"de-fra-1","deviceId":"pixel-1","clientVersion":"1.1.0"}'
```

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

## محدودیت‌های شناخته‌شده

- اپ روی دستگاه اندروید واقعی اجرا و تست نشده است (فقط بیلد، تست واحد و اعتبارسنجی کانفیگ با هستهٔ رسمی).
- Shadowsocks و Trojan در Xray 26 به‌عنوان deprecated علامت‌گذاری شده‌اند؛ پیشنهاد هسته: VLESS + Encryption.
- ترنسپورت‌های ws و grpc نیز در Xray 26 deprecated اعلام شده‌اند؛ مهاجرت پیشنهادی XHTTP است.

## مجوز

MIT — فایل [LICENSE](LICENSE) را ببینید.
