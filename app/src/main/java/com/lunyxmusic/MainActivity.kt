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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject

data class LocalTrack(val uri: String, val name: String)

class MainActivity : ComponentActivity() {
    private var tracks by mutableStateOf<List<LocalTrack>>(emptyList())
    private var favorites by mutableStateOf<Set<String>>(emptySet())
    private var currentIndex by mutableIntStateOf(-1)
    private var playing by mutableStateOf(false)
    private var shuffle by mutableStateOf(false)
    private var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
    private var search by mutableStateOf("")
    private var showFavorites by mutableStateOf(false)
    private var status by mutableStateOf("Ajoute tes fichiers audio pour commencer.")
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadSavedTracks()
        loadFavorites()
        player = ExoPlayer.Builder(this).build().also { p ->
            p.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    currentIndex = p.currentMediaItemIndex
                }
            })
        }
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
                primary = Color(0xFFB69CFF),
                background = Color(0xFF100D18),
                surface = Color(0xFF211B2C)
            )) {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Lunyx Music", style = MaterialTheme.typography.headlineLarge)
                        Text("Ta musique. Ton téléphone. Sans abonnement.", color = MaterialTheme.colorScheme.primary)
                        Button(onClick = { picker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text("＋ Ajouter des musiques")
                        }
                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Rechercher dans ma musique") }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = !showFavorites, onClick = { showFavorites = false }, label = { Text("Tout") })
                            FilterChip(selected = showFavorites, onClick = { showFavorites = true }, label = { Text("♥ Favoris (${favorites.size})") })
                        }
                        Text(status, style = MaterialTheme.typography.bodySmall)
                        Text(if (showFavorites) "Mes favoris" else "Ma bibliothèque · ${tracks.size}", style = MaterialTheme.typography.titleLarge)
                        val visibleTracks = tracks.withIndex().filter { (_, track) ->
                            (!showFavorites || favorites.contains(track.uri)) &&
                                track.name.contains(search, ignoreCase = true)
                        }
                        if (visibleTracks.isEmpty()) {
                            Text(if (tracks.isEmpty()) "Aucun morceau pour le moment. Ajoute des fichiers audio depuis ton téléphone." else "Aucun résultat.")
                        } else {
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                itemsIndexed(visibleTracks, key = { _, item -> item.value.uri }) { _, indexed ->
                                    val index = indexed.index
                                    val track = indexed.value
                                    Card(Modifier.fillMaxWidth().clickable { playTrack(index) }) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                (if (index == currentIndex) "♫ " else "♪ ") + track.name,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (index == currentIndex && playing) Text("En lecture")
                                            TextButton(onClick = { toggleFavorite(track.uri) }) {
                                                Text(if (favorites.contains(track.uri)) "♥" else "♡")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (currentIndex in tracks.indices) tracks[currentIndex].name else "Aucun morceau sélectionné",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    TextButton(onClick = { previousTrack() }, enabled = tracks.isNotEmpty()) { Text("⏮") }
                                    Button(onClick = { togglePlayback() }, enabled = currentIndex in tracks.indices) {
                                        Text(if (playing) "Pause" else "Lecture")
                                    }
                                    TextButton(onClick = { nextTrack() }, enabled = tracks.isNotEmpty()) { Text("⏭") }
                                    TextButton(onClick = { toggleFavoriteCurrent() }, enabled = currentIndex in tracks.indices) {
                                        Text(if (currentIndex in tracks.indices && favorites.contains(tracks[currentIndex].uri)) "♥" else "♡")
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    TextButton(onClick = { toggleShuffle() }) { Text(if (shuffle) "🔀 Aléatoire : ON" else "🔀 Aléatoire : OFF") }
                                    TextButton(onClick = { cycleRepeat() }) {
                                        Text(when (repeatMode) {
                                            Player.REPEAT_MODE_ONE -> "🔂 Répéter titre"
                                            Player.REPEAT_MODE_ALL -> "🔁 Répéter tout"
                                            else -> "Répétition : OFF"
                                        })
                                    }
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
        tracks.forEach { json.put(JSONObject().put("uri", it.uri).put("name", it.name)) }
        getSharedPreferences("lunyx_library", MODE_PRIVATE).edit().putString("tracks", json.toString()).apply()
    }

    private fun loadFavorites() {
        favorites = getSharedPreferences("lunyx_library", MODE_PRIVATE)
            .getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
    }

    private fun saveFavorites() {
        getSharedPreferences("lunyx_library", MODE_PRIVATE).edit()
            .putStringSet("favorites", favorites).apply()
    }

    private fun toggleFavorite(uri: String) {
        favorites = if (favorites.contains(uri)) favorites - uri else favorites + uri
        saveFavorites()
    }

    private fun toggleFavoriteCurrent() {
        if (currentIndex in tracks.indices) toggleFavorite(tracks[currentIndex].uri)
    }

    private fun toggleShuffle() {
        shuffle = !shuffle
        player?.shuffleModeEnabled = shuffle
    }

    private fun cycleRepeat() {
        repeatMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player?.repeatMode = repeatMode
    }

    private fun playTrack(index: Int) {
        if (index !in tracks.indices) return
        currentIndex = index
        val mediaItems = tracks.map { MediaItem.fromUri(Uri.parse(it.uri)) }
        player?.setMediaItems(mediaItems, index, 0L)
        player?.shuffleModeEnabled = shuffle
        player?.repeatMode = repeatMode
        player?.prepare()
        player?.play()
        playing = true
        status = "Lecture de tes fichiers audio. Tes favoris sont enregistrés sur ce téléphone."
    }

    private fun togglePlayback() {
        val p = player ?: return
        if (p.isPlaying) p.pause() else p.play()
        playing = p.isPlaying
    }

    private fun nextTrack() {
        val p = player ?: return
        if (p.hasNextMediaItem()) p.seekToNextMediaItem()
        else if (repeatMode == Player.REPEAT_MODE_ALL && tracks.isNotEmpty()) p.seekTo(0, 0)
    }

    private fun previousTrack() {
        val p = player ?: return
        if (p.currentPosition > 3000) p.seekTo(0)
        else if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem()
        else p.seekTo(0)
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}