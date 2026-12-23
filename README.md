<h1 align="center">
  <img src="https://github.com/spkdroid/C51/blob/master/app/src/main/res/mipmap-hdpi/ic_launcher.png" alt="Coupon" width="160"/>
  <br>
  Coupon
</h1>

<p align="center">Cash back offers from stores near you.</p>

Coupon is a small Android app with two screens: a grid of cash back offers, and a detail page for
each one. If you let it use your location, it only shows offers stocked at stores within 25 km and
tells you which store and how far away. If you don't, you get the full list.

The top of the list sums up what's on offer ("Earn up to $21.50, 14 offers at 2 stores within
25 km"). Below that you can filter by category (Pantry, Snacks, Health and so on) and sort by
cash back, name or distance. Tapping a card opens the offer with its photo, the nearest store and
a Directions button that hands off to your maps app. Light and dark themes are both supported.

The original backend is gone, so the repo includes a mock server that serves the same feed and
adds the location search. Everything runs on your machine.

## Quick start

You need JDK 17 or newer, the Android SDK with platform 37.2, and an emulator (AVD) created in
Android Studio's Device Manager.

On Windows (PowerShell):

```powershell
.\scripts\install.ps1
```

On macOS, Linux or Git Bash:

```sh
scripts/install.sh
```

The script starts the mock server on port 8080, boots your first AVD if nothing is running,
installs the debug app, grants it location access, places the emulator in Toronto and opens the
app. You should see offers from Queen West Market and Yorkville Grocer.

Some other things it can do:

```sh
scripts/install.sh --city vancouver                 # also: montreal, mountain-view
scripts/install.sh --lat 45.50 --lng -73.57         # anywhere
scripts/install.sh --set-location --city montreal   # move the device and reopen the app, nothing else
scripts/install.sh --avd Pixel_9_API_37 --port 9090
scripts/install.sh --stop                           # stops the server, and the emulator if the script started it
```

The PowerShell script takes the same options with PowerShell spelling: `-City vancouver`,
`-Lat 45.50 -Lng -73.57`, `-SetLocation`, `-Avd`, `-Port`, `-Stop`. If your machine blocks
scripts, run it as `powershell -ExecutionPolicy Bypass -File scripts\install.ps1`.

## How location works

On first launch the app asks for location. Android shows "Precise" and "Approximate", and either
is fine. Before the location goes to the server it's rounded to three decimals (about 100 m), so
the server never gets your exact position, even with precise.

- Allowed, location on: offers within 25 km, with the nearest store and distance on each card,
  and the "Nearest" sort orders them by distance.
- Location switched off on the phone: the app shows the system dialog to turn it on. If you say no,
  you get every offer and a banner with a "Turn on" button.
- Permission denied: every offer, and a banner with "Allow". After a second "no" Android won't show
  the dialog again, so the button opens the app's settings page instead.
- No fix within 10 seconds: every offer, and "Try again".

The app checks again whenever it comes back to the foreground, so you can change the setting and
switch back.

### Emulator notes

- The app asks for a fresh location each time. With "Approximate", Android only updates the
  location about every 10 minutes, so if you move the emulator and the list doesn't change, that's
  why. The install script grants precise location to avoid this.
- Test locations don't update by themselves, and the app ignores a location older than 30 minutes
  (on a real phone that would be a stale fix). So if the emulator sits idle for half an hour, the
  app says it couldn't find your location. Run `--set-location` again and it's back.
- On current emulator images, `adb emu geo fix` doesn't always reach apps. The scripts set the
  location through Android's test location providers instead, which works reliably. That's what
  `--set-location` does.

## Running it by hand

If you'd rather not use the script:

```sh
./gradlew :mock-server:run          # leave this running
./gradlew :app:installDebug         # in another terminal, with an emulator open
```

The debug build talks to `http://10.0.2.2:8080/`, which is how the emulator reaches your
computer's localhost. Cleartext HTTP is allowed for that address in debug builds only.

On Android 17 (API 37) the app also asks for "nearby devices" access. That's Android's local
network permission, and without it the emulator can't reach `10.0.2.2`. Only the debug build asks
for it.

To set the emulator's location yourself:

```sh
adb shell appops set com.android.shell android:mock_location allow
adb shell cmd location providers add-test-provider gps
adb shell cmd location providers set-test-provider-enabled gps true
adb shell cmd location providers set-test-provider-location gps --location 49.2827,-123.1207
```

On a physical device, forward the port and point the app at localhost:

```sh
adb reverse tcp:8080 tcp:8080
./gradlew :app:installDebug -Pcoupon.debugBaseUrl=http://localhost:8080/
```

## The mock server

It's a small Ktor app in `mock-server/`. It serves the 23 offers recovered from the original app's
test fixture, plus eight made-up stores in four cities that stock them.

| City | Stores |
| --- | --- |
| Toronto | Queen West Market, Yorkville Grocer |
| Vancouver | Gastown Fresh, Kitsilano Market |
| Montreal | Plateau Épicerie, Old Port Grocer |
| Mountain View | Castro Street Market, Shoreline Grocer |

### API

`GET /c51/coupons.php` returns every offer, in the same shape as the old server:

```json
{
  "batch_id": 0,
  "offers": [
    {
      "offer_id": "40408", "name": "Buy 2: Select TRISCUIT Crackers",
      "image_url": "http://localhost:8080/images/40408.png?v=2", "cash_back": 1.0, "category": "snacks"
    }
  ]
}
```

Add `lat` and `lng` (and optionally `radius_km`, default 25, max 500) to get only the offers
stocked nearby, closest first, each with its nearest store:

```sh
curl "http://localhost:8080/c51/coupons.php?lat=43.6532&lng=-79.3832"
```

```json
{
  "batch_id": 0,
  "location": { "latitude": 43.6532, "longitude": -79.3832, "radius_km": 25.0 },
  "offers": [
    {
      "offer_id": "40408",
      "name": "Buy 2: Select TRISCUIT Crackers",
      "image_url": "http://localhost:8080/images/40408.png?v=2",
      "cash_back": 1.0,
      "category": "snacks",
      "nearest_store": {
        "store_id": "queen-west", "name": "Queen West Market", "city": "Toronto",
        "latitude": 43.6472, "longitude": -79.4006, "distance_km": 1.55
      }
    }
  ]
}
```

`category` is one of `pantry`, `snacks`, `health`, `household` or `personal_care`. The old server
didn't send it, and the app treats a missing or unknown category as "Other".

If no store is in range, `offers` comes back empty. A bad or incomplete location (for example
`lat` without `lng`) gets a 400 with an `error` message.

Other endpoints:

| Endpoint | What it's for |
| --- | --- |
| `GET /c51/stores` | All stores with coordinates, handy for picking test locations |
| `GET /images/{offer_id}.png` | The offer's product image, 800×600 (see below) |
| `GET /_mock/scenario` | Which scenario is active |
| `POST /_mock/scenario/{name}` | Switch scenario while the app is running |
| `GET /health` | Returns `ok` |

### Product images

Every offer has an image. The original feed pointed at small (120×120) product photos on the old
CDN, and those still load, so the server downloads each one the first time it's asked for and
draws it on a white card over a soft background in the category's colour. That gives every tile
the same size and look, whatever the source photo was like.

The photos are cached in your temp folder (`coupon-mock-server/photos`), not in the repo, so after
the first run the server doesn't need the internet for them. If a photo can't be downloaded, the
server draws a simple illustration for the category instead (a jar for pantry, a spray bottle for
household and so on), and the app has its own placeholder in case an image doesn't load at all.

```sh
./gradlew :mock-server:run --args="--offline-images"           # never download, illustrations only
./gradlew :mock-server:run --args="--image-cache /some/folder"  # keep the photos somewhere else
```

Image URLs end in `?v=2`. If you change how images are drawn, bump `IMAGE_VERSION` in
`OfferImageRenderer.kt` so the app doesn't keep showing the old ones from its cache.

### Scenarios

Switch these while the app is open to see how it handles each case:

| Scenario | What happens |
| --- | --- |
| `normal` | Offers right away (default) |
| `slow` | Offers after 3 seconds |
| `empty` | No offers |
| `error` | HTTP 500. The app keeps showing what it has cached |
| `malformed` | A body that isn't JSON |

```sh
curl -X POST http://localhost:8080/_mock/scenario/slow
./gradlew :mock-server:run --args="--port 9090 --scenario error"
```

If you run the server on another port, build the app with
`-Pcoupon.debugBaseUrl=http://10.0.2.2:9090/` or change it in `gradle.properties`.

## Building and testing

```sh
./gradlew :app:testDebugUnitTest :mock-server:test   # JVM tests
./gradlew :app:connectedDebugAndroidTest             # Room and Compose tests, needs a device or emulator
./gradlew :app:lintDebug
./gradlew :app:assembleRelease                       # R8-minified release build
```

GitHub Actions runs the JVM tests, lint and a debug build on pushes to master and on pull
requests (`.github/workflows/ci.yml`).

## What it's built with

Kotlin 2.5, Jetpack Compose with Material 3, Navigation 3, Hilt, Retrofit 3 with OkHttp 5 and
kotlinx.serialization, Room, Coil 3, and the Fused Location Provider from Google Play services.
The mock server uses Ktor 3. Versions are in `gradle/libs.versions.toml`.

The code is laid out like this:

```
app/src/main/kotlin/com/check/coupon
├── data
│   ├── local        Room cache of the last offer list
│   ├── location     Gets one location fix from Fused Location
│   ├── remote       Retrofit API and JSON models
│   └── repository   Fetches offers and writes them to the cache
├── di               Hilt modules
├── model            Offer, categories, GeoPoint, sort orders
└── ui
    ├── offers       Offer grid, summary card, filters, sort menu, ViewModel
    ├── detail       Offer detail, directions and sharing
    ├── common       Offer image, loading placeholders, formatting, shared-element helpers
    ├── location     Permission and location-setting prompts, the banner
    ├── navigation   Routes
    └── theme        Colours, type (Plus Jakarta Sans), shapes
```

The screens only read from the Room cache. A refresh fetches from the server and replaces the
cache, so the last list you saw is still there when you're offline.

## Author

**Ramkumar Velmurugan** - <a href="http://www.spkdroid.com/CV/">Portfolio</a>

## License

    Copyright 2020 Ramkumar Velmurugan

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.
