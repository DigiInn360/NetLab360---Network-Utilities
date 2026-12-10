# Contributing to NetLab 360

Thanks for helping make NetLab 360 better. NetLab 360 is an open-source project by
[DigiInn360](https://digiinn360.com).

## Ways to help

- **Report a bug:** open an issue with the *Bug report* template. Include your Android version, device, the tool,
  what you expected and what happened.
- **Suggest a feature:** open an issue with the *Feature request* template and describe the problem it solves.
- **Send a pull request:** small, focused changes are easiest to review. For larger changes, open an issue first so
  we can agree on the approach.
- **Security issues:** do not open a public issue. Follow [SECURITY.md](SECURITY.md).

## Development setup

- JDK 21 and the Android SDK (compile SDK 37). Android Studio is optional.
- Clone the repository and run `./gradlew :app:assembleDebug`.
- The project uses three modules: `:core-network` and `:core-domain` are pure Kotlin and must never import Android
  classes; `:app` holds the Compose UI, ViewModels and Hilt wiring.

## Before you open a pull request

1. Write or update tests first (JUnit 5 + MockK). New logic in `:core-network` and `:core-domain` needs unit tests.
2. Run the checks:
   ```
   ./gradlew test
   ./gradlew ktlintCheck detekt
   ./gradlew :app:assembleDebug
   ```
3. Follow the UI rules in [CLAUDE.md](CLAUDE.md) and [DESIGN.md](DESIGN.md): every string in `strings.xml`, colours
   from `MaterialTheme.colorScheme`, animated state changes, and reduced-motion support.
4. Keep [README.md](README.md) in sync with what the tools actually do.
5. Use clear commit messages that say what changed and why.

On a memory-constrained machine, run one Gradle command at a time.

## Licence of contributions

By contributing, you agree that your contributions are licensed under the [MIT License](LICENSE).
