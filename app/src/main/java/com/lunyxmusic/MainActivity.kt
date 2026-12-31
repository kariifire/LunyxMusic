package com.lunyxmusic

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.AuthorizationException
import net.openid.appauth.ResponseTypeValues
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

class MainActivity : ComponentActivity() {
    private lateinit var authService: AuthorizationService
    private val http = OkHttpClient()
    private var accessToken: String? = null
    private var status by mutableStateOf("Connecte-toi à Spotify pour importer tes playlists.")
    private var playlists by mutableStateOf<List<String>>(emptyList())
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authService = AuthorizationService(this)
        handleAuthResponse(intent)
        setContent {
            val audioPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) playLocalAudio(uri)
            }
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Lunyx Music", style = MaterialTheme.typography.headlineLarge)
                        Text("Tes playlists Spotify et ta musique locale.")
                        Button(onClick = { startSpotifyLogin() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Se connecter à Spotify")
                        }
                        Button(onClick = { loadPlaylists() }, modifier = Modifier.fillMaxWidth(), enabled = accessToken != null) {
                            Text("Importer mes playlists")
                        }
                        Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Choisir un fichier audio")
                        }
                        Text(status)
                        if (playlists.isNotEmpty()) {
                            Text("Mes playlists", style = MaterialTheme.typography.titleLarge)
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(playlists) { name ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Text(name, modifier = Modifier.padding(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startSpotifyLogin() {
        val clientId = BuildConfig.SPOTIFY_CLIENT_ID
        if (clientId.isBlank() || clientId == "PASTE_SPOTIFY_CLIENT_ID_HERE") {
            status = "Ajoute ton Client ID Spotify dans app/build.gradle.kts."
            return
        }
        val config = AuthorizationServiceConfiguration(
            Uri.parse("https://accounts.spotify.com/authorize"),
            Uri.parse("https://accounts.spotify.com/api/token")
        )
        val redirect = Uri.parse("com.lunyxmusic://callback")
        val verifier = ByteArray(32).also { SecureRandom().nextBytes(it) }
            .let { Base64.encodeToString(it, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP) }
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val request = AuthorizationRequest.Builder(
            config, clientId, ResponseTypeValues.CODE, redirect
        ).setScope("playlist-read-private playlist-read-collaborative")
            .setCodeVerifier(verifier, challenge, "S256")
            .build()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        val success = PendingIntent.getActivity(
            this, 10, Intent(this, MainActivity::class.java).setAction("SPOTIFY_AUTH_RESPONSE"), flags
        )
        val cancel = PendingIntent.getActivity(
            this, 11, Intent(this, MainActivity::class.java), flags
        )
        status = "Ouverture de Spotify…"
        authService.performAuthorizationRequest(request, success, cancel)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthResponse(intent)
    }

    private fun handleAuthResponse(intent: Intent?) {
        if (intent == null || intent.action != "SPOTIFY_AUTH_RESPONSE") return
        val response = AuthorizationResponse.fromIntent(intent)
        val exception = AuthorizationException.fromIntent(intent)
        if (response == null) {
            status = "Connexion Spotify annulée ou impossible : ${exception?.errorDescription ?: "erreur inconnue"}"
            return
        }
        status = "Connexion en cours…"
        authService.performTokenRequest(response.createTokenExchangeRequest()) { token, error ->
            runOnUiThread {
                if (token?.accessToken != null) {
                    accessToken = token.accessToken
                    status = "Spotify connecté. Tu peux importer tes playlists."
                } else {
                    status = "Échec de connexion : ${error?.errorDescription ?: "réessaie"}"
                }
            }
        }
    }

    private fun loadPlaylists() {
        val token = accessToken ?: return
        status = "Chargement des playlists…"
        Thread {
            try {
                val request = Request.Builder()
                    .url("https://api.spotify.com/v1/me/playlists?limit=50")
                    .header("Authorization", "Bearer $token")
                    .build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IllegalStateException("Spotify HTTP ${response.code}")
                    val json = JSONObject(response.body?.string().orEmpty())
                    val items = json.getJSONArray("items")
                    val names = (0 until items.length()).map { items.getJSONObject(it).getString("name") }
                    runOnUiThread {
                        playlists = names
                        status = "${names.size} playlist(s) importée(s). Les morceaux Spotify ne sont pas téléchargés."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread { status = "Impossible de charger les playlists : ${e.message}" }
            }
        }.start()
    }

    private fun playLocalAudio(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) { }
        player?.release()
        player = ExoPlayer.Builder(this).build().also {
            it.setMediaItem(MediaItem.fromUri(uri))
            it.prepare()
            it.play()
        }
        status = "Lecture du fichier audio local."
    }

    override fun onDestroy() {
        player?.release()
        authService.dispose()
        super.onDestroy()
    }
}
