# Contributing to We Rise DFW

Thanks for wanting to help. This app points people in Dallas–Fort Worth to free food, clothing,
and shelter, so even small fixes matter.

This is a personal open-source project run by one maintainer. Pull requests are welcome, but
there is no promise that every one will be merged.

Everyone taking part is expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

## Ways to help

- **Fix provider data.** Wrong hours, a closed location, or a missing provider. See
  [Adding or updating providers](#adding-or-updating-providers).
- **Report bugs.** Open an issue with steps to reproduce, your Android version, and your device.
- **Improve translations** of the README and user guide (`README.*.md`, `USER_GUIDE.*.md`).
- **Code changes.** Bug fixes, accessibility, performance, tests.

Security problems are different: **do not open a public issue.** Follow [SECURITY.md](SECURITY.md).

## Development setup

See [Build & run](README.md#build--run) in the README for the full steps. In short:

```bash
git clone https://github.com/ShaneWWatson/We-Rise-DFW.git
cd We-Rise-DFW
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

## Before you open a pull request

Run these from the project root and make sure they pass:

```bash
./gradlew lint                 # Android Lint
./gradlew test                 # JVM unit tests
./gradlew assembleDebug        # the app still builds
```

If you have a device or emulator attached, also run:

```bash
./gradlew connectedAndroidTest # instrumented tests
```

GitHub Actions CI runs `testDebugUnitTest`, `lintDebug`, `assembleDebug`, and
`compileDebugAndroidTestKotlin` automatically on pull requests to `main`.

## Pull request guidelines

1. **Branch from `main`** and keep each PR focused on one change.
2. **Describe what and why.** Link the issue if there is one. Add screenshots for UI changes.
3. **Protect user privacy.** Do not add analytics, crash reporters, ad SDKs, or anything that
   stores, logs, or sends the user's location. See [Privacy first](README.md#privacy-first).
4. **Keep it light.** The app uses classic XML views and avoids Google Play Services on purpose.
   Discuss new dependencies in an issue before adding them.
5. **Declare dependency versions** in `gradle/libs.versions.toml`, not inline in build files.
6. **Do not commit build outputs or secrets.** No `.apk`, `.aab`, keystores, `local.properties`,
   or API keys.
7. **Update the docs** if behaviour changes. If you change `README.md` or `USER_GUIDE.md`, note in
   the PR that the translated copies need the same change, so they don't drift.

## Code style

- Kotlin, following the official
  [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html).
- Indent with **4 spaces**, matching `.editorconfig` and `kotlin.code.style=official`.
- Use Android Studio's **Code → Reformat Code** before committing.
- Put user-visible text in `app/src/main/res/values/strings.xml`, not hard-coded in Kotlin or
  layouts.
- Add KDoc to public classes and non-obvious functions.

## Commit messages

- Short summary line in the imperative mood, about 50–72 characters
  (for example, `Fix open/closed status for overnight hours`).
- A blank line, then more detail if needed.

## Adding or updating providers

The bundled provider list lives in
`app/src/main/java/com/riseup/werisedfw/data/SeedData.kt`.

- Give each entry a stable, unique `id`. Never reuse or renumber an existing `id`.
- Fill in `name`, `category`, address, phone, hours, latitude/longitude, the faith-based flag,
  a short blurb, and the website.
- Write hours in the format documented in `util/HoursParser.kt`.
- Keep the location inside the DFW bounding box in `data/DfwBounds.kt`.
- In the PR, link a public source for the information (the provider's website or an official
  listing) so it can be checked.

## Translations

- In-app translation is done on the device by Google ML Kit, so there are no per-language
  `strings.xml` files to maintain.
- Documentation is translated by hand into Spanish (`.es`), Arabic (`.ar`), and Chinese (`.zh`).
  Fixes from native speakers are very welcome.

## License

By contributing, you agree that your contributions are licensed under the project's
[MIT License](LICENSE).
