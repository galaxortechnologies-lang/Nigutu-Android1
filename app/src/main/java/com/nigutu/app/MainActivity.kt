package com.nigutu.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import android.content.ComponentName

private val Ink = Color(0xFF101014)
private val SurfaceDark = Color(0xFF1C1C24)
private val Accent = Color(0xFFB8F36B)

class MainActivity : ComponentActivity() {
    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val repository by lazy { MusicRepository(this) }
    private var tracks by mutableStateOf<List<MusicTrack>>(emptyList())
    private var permissionGranted by mutableStateOf(false)
    private var currentTrack by mutableStateOf<MusicTrack?>(null)
    private var isPlaying by mutableStateOf(false)

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            permissionGranted = granted
            if (granted) refreshLibrary()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({ controller = runCatching { future.get() }.getOrNull() }, ContextCompat.getMainExecutor(this))
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
        permissionGranted = ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
        if (permissionGranted) refreshLibrary() else permissionLauncher.launch(permission)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                background = Ink, surface = SurfaceDark, primary = Accent,
                onPrimary = Ink, onBackground = Color.White, onSurface = Color.White
            )) {
                NigutuScreen(
                    tracks, permissionGranted, currentTrack, isPlaying,
                    onRequestPermission = { permissionLauncher.launch(permission) },
                    onRefresh = ::refreshLibrary,
                    onPlay = ::playTrack,
                    onTogglePlayback = ::togglePlayback
                )
            }
        }
    }

    private fun refreshLibrary() {
        tracks = runCatching { repository.loadTracks() }.getOrDefault(emptyList())
    }

    private fun playTrack(track: MusicTrack) {
        currentTrack = track
        val activeController = controller ?: return
        activeController.setMediaItem(MediaItem.fromUri(track.contentUri))
        activeController.prepare()
        activeController.play()
        isPlaying = true
    }

    private fun togglePlayback() {
        val activeController = controller ?: return
        if (activeController.isPlaying) activeController.pause() else activeController.play()
        isPlaying = activeController.isPlaying
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onDestroy()
    }
}

@Composable
private fun NigutuScreen(
    tracks: List<MusicTrack>,
    permissionGranted: Boolean,
    currentTrack: MusicTrack?,
    isPlaying: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlay: (MusicTrack) -> Unit,
    onTogglePlayback: () -> Unit
) {
    Scaffold(
        containerColor = Ink,
        bottomBar = {
            NavigationBar(containerColor = SurfaceDark, contentColor = Color.White) {
                NavigationBarItem(selected = true, onClick = {}, icon = { Icon(Icons.Default.MusicNote, null) }, label = { Text("Library") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Text("⌕", fontSize = 22.sp) }, label = { Text("Explore") })
                NavigationBarItem(selected = false, onClick = {}, icon = { Text("♡", fontSize = 20.sp) }, label = { Text("Favorites") })
            }
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF252536), Ink)))
                .padding(padding).padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(28.dp))
            Text("NIGUTU", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Text("Your sound.", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("A home for your music", color = Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(26.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Your library", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefresh) { Text("Refresh", color = Accent) }
            }
            if (!permissionGranted) {
                Text("Allow audio access to scan music stored on this device.", color = Color.LightGray)
                Button(onClick = onRequestPermission) { Text("Allow access") }
            } else if (tracks.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.MusicNote, null, tint = Accent, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("No music found", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Audio files on your device will appear here.", color = Color.LightGray)
                    }
                }
            } else {
                Text("${tracks.size} tracks on this device", color = Color.Gray, fontSize = 12.sp)
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tracks, key = { it.id }) { track ->
                        Row(
                            Modifier.fillMaxWidth().background(SurfaceDark, RoundedCornerShape(16.dp))
                                .clickable { onPlay(track) }.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(44.dp).background(Color(0xFF30303D), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.MusicNote, null, tint = Accent)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(track.title, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
                            }
                            Icon(Icons.Default.PlayArrow, null, tint = Accent)
                        }
                    }
                }
            }
            currentTrack?.let { track ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        .background(SurfaceDark, RoundedCornerShape(18.dp))
                        .clickable { onTogglePlayback() }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.MusicNote, null, tint = Accent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color = Color.White, maxLines = 1)
                        Text(track.artist, color = Color.Gray, fontSize = 12.sp)
                    }
                    Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Accent)
                }
            }
        }
    }
}
