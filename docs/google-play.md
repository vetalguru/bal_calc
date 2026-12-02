# Google Play

What the repository has for Google Play, and what is done by hand in the
Play Console.

## In the repository

| What | Where |
|---|---|
| The bundle (AAB), signed with the release key | each GitHub release: `Holdmark-<version>-android-arm64-release.aab` (`.github/workflows/release.yml`, next to the APK) |
| Target SDK 36 (Android 16), as Play asks of new apps and updates | `kmp/gradle/libs.versions.toml` |
| Privacy policy (en, ru, uk) | `docs/privacy-policy.md`, at https://github.com/vetalguru/bal_calc/blob/master/docs/privacy-policy.md |
| Store listing texts: title, short and full description, what's new | `fastlane/metadata/android/<locale>/` (`en-US`, `ru-RU`, `uk`); `changelogs/<versionCode>.txt` |
| Icon 512 x 512, feature graphic 1024 x 500, 6 phone screenshots 1080 x 2160 | `fastlane/metadata/android/<locale>/images/` |

The layout is fastlane's (`fastlane supply`), so the listing can also be
uploaded from the command line; by hand it is copied into the Console.

Play's limits: title 30 characters, short description 80, full description
4000, what's new 500. Screenshots and the feature graphic are 24-bit PNG
(no alpha); the icon may have it.

### The pictures again

After a change to the screens, the screenshots and the feature graphic
are made again by a test that runs only when asked:

```bash
cd kmp
./gradlew :shared:desktopTest --tests '*StoreAssetsTest*' -PstoreAssets=$(cd .. && pwd)/fastlane/metadata/android
```

It opens the app with the sample rifle and cartridge, in each language,
600 m and wind 4 m/s from 2 o'clock, and saves: the solution, the range
card, the rifle on its drawing, the conditions, the Tools tab and range
from the reticle.

### What's new for a release

Add `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` in
each language (500 characters at most), with the version raise.

## Once, in the Play Console

1. **Developer account.** A personal account made after 13 November 2023
   must run a **closed test with at least 12 testers, opted in for 14 days
   in a row**, before it can ask for production. Testers join through the
   test's link and install from Play. An organisation account (needs a
   D-U-N-S number) is exempt.
2. **Create the app.** Name: Holdmark. Default language: as you like (the
   texts are in English, Russian and Ukrainian). App, free.
3. **App signing.** Use Play App Signing. Upload the first bundle signed
   with the existing release key (`docs/android-release.md`); Play keeps
   its own app signing key and the release key becomes the upload key.
   Keep the keystore: every later bundle is signed with it.
4. **Store listing.** Copy the texts and pictures from
   `fastlane/metadata/android/<locale>/` into each language.
   Category: Tools (or Sports). Contact e-mail: vetalguru@gmail.com.
   Privacy policy: the URL above.
5. **App content.**
   - **Privacy policy:** the URL above.
   - **Ads:** no ads.
   - **App access:** all of it without an account.
   - **Content rating** (IARC questionnaire): a reference app; answer
     honestly that it is about firearms and shooting (weapons are named,
     there is no violence, no purchase of weapons or ammunition in it).
   - **Target audience:** 18 and over; not for children.
   - **Data safety:** no data collected, no data shared. Location and
     the camera are used only on the device and nothing leaves it (the
     app has no internet permission), so they are not "collected" in
     Play's sense. No account, nothing to delete on a server.
   - **Government, financial, health apps:** no.
6. **Countries.** Choose where to publish.

### On Google Play's policy

The app does not sell firearms or ammunition and has no instructions for
making them. A cartridge's handload fields (powder, charge, COAL) are the
owner's own record, not a recipe library; the listing says so. Keep it
that way in texts and screenshots.

## Each release

1. Raise the version (`docs/github-release.md`): `versionCode` must grow
   for Play.
2. Add `changelogs/<versionCode>.txt` in each language.
3. Tag and publish the GitHub release; take the `.aab` from it.
4. In the Console: the track (closed testing first, production after
   it), "Create new release", upload the `.aab`, paste what's new, review,
   roll out.

## Known to look at before production

- Russian labels at phone width are cut on the solution screen
  ("Вертикал…", "Горизо…") and in the rifle and cartridge pickers; worth
  a fix before production screenshots.
- The app is arm64 only: no x86_64 (Chromebooks, emulators on Intel); Play
  accepts it, it just does not show the app to those devices.
- No R8 shrinking yet (`isMinifyEnabled = false`): the app is larger than
  it needs to be; not required by Play.
