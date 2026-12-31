package com.lunyxmusic

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray

data class LocalTrack(val uri: String, val name: String)

class MainActivity : ComponentActivity() {
    private var tracks by mutableStateOf<List<LocalTrack>>(emptyList())
    private var currentIndex by mutableIntStateOf(-1)
    private var playing by mutableStateOf(false)
    private var status by mutableStateOf("Ajoute tes fichiers audio pour commencer.")
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSavedTracks()
        player = ExoPlayer.Builder(this).build()
        setContent {
            val picker = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenMultipleDocuments()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    uris.forEach { uri ->
                        try {
                            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        } catch (_: Exception) {}
                    }
                    val additions = uris.map { uri -> LocalTrack(uri.toString(), displayName(uri)) }
                    tracks = (tracks + additions).distinctBy { it.uri }
                    saveTracks()
                    status = "${tracks.size} morceau(x) dans ta bibliothèque."
                    if (currentIndex == -1 && tracks.isNotEmpty()) playTrack(0)
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = androidx.compose.ui.graphics.Color(0xFFB69CFF),
                background = androidx.compose.ui.graphics.Color(0xFF100D18),
                surface = androidx.compose.ui.graphics.Color(0xFF211B2C)
            )) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Lunyx Music", style = MaterialTheme.typography.headlineLarge)
                        Text("Ta musique. Ton téléphone. Sans abonnement.", color = MaterialTheme.colorScheme.primary)
                        Button(
                            onClick = { picker.launch(arrayOf("audio/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("＋ Ajouter des musiques") }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Text("Ma bibliothèque · ${tracks.size}", style = MaterialTheme.typography.titleLarge)
                        if (tracks.isEmpty()) {
                            Text("Aucun morceau pour le moment. Ajoute des fichiers audio depuis ton téléphone.")
                        } else {
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(tracks) { index, track ->
                                    Card(Modifier.fillMaxWidth().clickable { playTrack(index) }) {
                                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                (if (index == currentIndex) "♫  " else "♪  ") + track.name,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (index == currentIndex && playing) Text("En lecture")
                                        }
                                    }
                                }
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(if (currentIndex in tracks.indices) tracks[currentIndex].name else "Aucun morceau sélectionné",
                                    style = MaterialTheme.typography.titleMedium)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    TextButton(onClick = { previousTrack() }, enabled = tracks.isNotEmpty()) { Text("⏮") }
                                    Button(onClick = { togglePlayback() }, enabled = currentIndex in tracks.indices) {
                                        Text(if (playing) "Pause" else "Lecture")
                                    }
                                    TextButton(onClick = { nextTrack() }, enabled = tracks.isNotEmpty()) { Text("⏭") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun displayName(uri: Uri): String {
        var name = "Fichier audio"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0) name = cursor.getString(column) ?: name
            }
        }
        return name
    }

    private fun loadSavedTracks() {
        val raw = getSharedPreferences("lunyx_library", MODE_PRIVATE).getString("tracks", "[]") ?: "[]"
        try {
            val json = JSONArray(raw)
            tracks = (0 until json.length()).map {
                val item = json.getJSONObject(it)
                LocalTrack(item.getString("uri"), item.getString("name"))
            }
        } catch (_: Exception) { tracks = emptyList() }
    }

    private fun saveTracks() {
        val json = JSONArray()
        tracks.forEach {
            json.put(org.json.JSONObject().put("uri", it.uri).put("name", it.name))
        }
        getSharedPreferences("lunyx_library", MODE_PRIVATE).edit().putString("tracks", json.toString()).apply()
    }

    private fun playTrack(index: Int) {
        if (index !in tracks.indices) return
        currentIndex = index
        val mediaItems = tracks.map { MediaItem.fromUri(Uri.parse(it.uri)) }
        player?.setMediaItems(mediaItems, index, 0L)
        player?.prepare()
        player?.play()
        playing = true
        status = "Lecture hors ligne possible avec tes fichiers enregistrés."
    }

    private fun togglePlayback() {
        val p = player ?: return
        if (p.isPlaying) { p.pause(); playing = false }
        else { p.play(); playing = true }
    }

    private fun nextTrack() {
        val p = player ?: return
        if (currentIndex < tracks.lastIndex) {
            p.seekToNextMediaItem()
            currentIndex++
            playing = true
        }
    }

    private fun previousTrack() {
        val p = player ?: return
        if (currentIndex > 0) {
            p.seekToPreviousMediaItem()
            currentIndex--
            playing = true
        } else p.seekTo(0)
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
