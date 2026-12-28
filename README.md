# Kumony

Kumony is an Android 8+ anime and manga client foundation inspired by the information architecture of Aniyomi-style apps. It uses AniList for lawful metadata and discovery, with an extension contract planned for user-configured sources.

## Current foundation

- Kotlin and Jetpack Compose
- Material 3 dark UI with selectable accent colors
- Android 8.0/API 26 minimum
- Responsive phone/tablet dashboard layout
- Anime and manga dashboard modes
- AniList GraphQL discovery and detail fetching
- Browser-based AniList OAuth launch using client ID `62093`
- `kumony://auth` deep-link callback
- Detail screen with title, cover, description, trailer link, and progress controls
- Numeric-only progress editor with minus/plus controls
- More screen with Appearance and Extensions entry points

## Build from GitHub Actions

The repository includes a manually triggerable workflow. Use **Actions → Build Kumony Android APK → Run workflow** to build and upload a debug APK artifact.

## AniList configuration

The public client ID is safe to ship in the app. Do not commit an AniList client secret. If AniList requires a secret for the authorization-code token exchange, keep it in a secure backend or GitHub Actions secret and never place it in Kotlin source.

## Mobile GitHub instructions

1. Open `github.com/sloth632/kumony` in your browser.
2. Tap **Actions**.
3. Select **Build Kumony Android APK**.
4. Tap **Run workflow** and choose `main`.
5. Open the completed run and download the APK from **Artifacts**.
