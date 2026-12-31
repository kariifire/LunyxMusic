# Lunyx Music

Application Android native en Kotlin et Jetpack Compose.

## Fonctions
- Connexion Spotify avec OAuth Authorization Code + PKCE.
- Import des noms de playlists accessibles par l'API Spotify.
- Sélection et lecture de fichiers audio locaux sur le téléphone.

L'application n'extrait ni ne télécharge les morceaux Spotify. Elle affiche les playlists et lit les fichiers audio locaux que l'utilisateur choisit.

## Configuration Spotify
Dans le tableau de bord Spotify, l'URI de redirection doit être exactement :
`com.lunyxmusic://callback`

Le Client ID est configuré dans `app/build.gradle.kts` via `SPOTIFY_CLIENT_ID`. Le Client Secret ne doit jamais être intégré à une application Android.

## Construire l'APK
Le dépôt contient un workflow GitHub Actions dans `.github/workflows/build-apk.yml`.
- Il se lance automatiquement à chaque push sur `main`.
- Pour le lancer manuellement : ouvrir l'onglet **Actions**, choisir **Build Lunyx Music APK**, puis **Run workflow**.
- Une fois la compilation terminée, télécharger l'artefact `lunyx-music-debug-apk`.

La compilation doit encore être vérifiée par GitHub Actions. Aucun APK n'est considéré prêt tant que le workflow n'a pas réussi.
