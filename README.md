# Lunyx Music

Projet Android natif (Kotlin + Jetpack Compose) : connexion Spotify OAuth PKCE,
import des playlists et lecture de fichiers audio locaux.

## Prérequis
- Android Studio récent (JDK 17, Android SDK 35)
- Un compte développeur Spotify et une application créée sur le tableau de bord Spotify

## Configuration Spotify
1. Ouvrir https://developer.spotify.com/dashboard et créer une application.
2. Dans les paramètres de l'application, ajouter exactement cette Redirect URI :
   `com.lunyxmusic://callback`
3. Copier le Client ID.
4. Ouvrir `app/src/main/java/com/lunyxmusic/MainActivity.kt` et remplacer
   `PASTE_SPOTIFY_CLIENT_ID_HERE` par le Client ID.

L'application utilise OAuth Authorization Code + PKCE. Aucun Client Secret n'est
nécessaire ni ne doit être intégré dans une application Android.

## Construire l'APK
1. Ouvrir ce dossier dans Android Studio.
2. Laisser Gradle synchroniser et installer les composants SDK demandés.
3. Pour un APK debug : **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. Le fichier sera produit dans `app/build/outputs/apk/debug/app-debug.apk`.

## Import Spotify : limites
L'app importe les noms des playlists, titres, artistes et pochettes accessibles
par l'API Spotify. Elle ne télécharge pas les morceaux Spotify et ne débloque pas
Spotify Premium. La lecture intégrée concerne les fichiers audio locaux choisis
sur le téléphone.

## Vérification
Le projet source est fourni. La compilation n'a pas été exécutée ici : elle
nécessite Android SDK/Gradle dans un environnement Android.


## Compilation automatique avec GitHub Actions
Après avoir envoyé tous les fichiers du projet dans un dépôt GitHub sur la branche
`main`, ouvrir l'onglet **Actions**, sélectionner **Build Lunyx Music APK** puis
**Run workflow**. À la fin, ouvrir l'exécution réussie et télécharger
l'artefact `lunyx-music-debug-apk`. Il contient `app-debug.apk`.
