package com.sloth632.kumony

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryAdd
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.sloth632.kumony.ui.theme.KumonyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val ANILIST_CLIENT_ID = "62093"
private const val ANILIST_REDIRECT_URI = "kumony://auth"
private const val ANILIST_GRAPHQL = "https://graphql.anilist.co"

internal enum class MediaMode { ANIME, MANGA }
private enum class AppTab { DASHBOARD, LIBRARY, MORE }

internal data class MediaItem(
    val id: Int,
    val title: String,
    val cover: String,
    val banner: String,
    val description: String,
    val trailerUrl: String?,
    val episodes: Int?,
    val chapters: Int?,
    val score: Int?
)

internal data class MediaSection(val title: String, val items: List<MediaItem>)

internal class MainViewModel : ViewModel() {
    var animeSections by mutableStateOf<List<MediaSection>>(emptyList())
        private set
    var mangaSections by mutableStateOf<List<MediaSection>>(emptyList())
        private set
    var selectedItem by mutableStateOf<MediaItem?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        load(MediaMode.ANIME)
    }

    fun load(mode: MediaMode) {
        if (isLoading) return
        isLoading = true
        error = null
        viewModelScope.launch {
            runCatching { AniListClient.fetchSections(mode) }
                .onSuccess { sections -> if (mode == MediaMode.ANIME) animeSections = sections else mangaSections = sections }
                .onFailure { error = it.message ?: "Unable to load AniList data" }
            isLoading = false
        }
    }

    fun open(item: MediaItem) {
        selectedItem = item
    }

    fun closeDetails() {
        selectedItem = null
    }
}

private object AniListClient {
    suspend fun fetchSections(mode: MediaMode): List<MediaSection> = withContext(Dispatchers.IO) {
        val type = if (mode == MediaMode.ANIME) "ANIME" else "MANGA"
        val sections = listOf(
            "Trending Now" to "TRENDING_DESC",
            "Popular" to "POPULARITY_DESC",
            "Top Rated" to "SCORE_DESC",
            "New Releases" to "START_DATE_DESC"
        )
        sections.map { (title, sort) -> MediaSection(title, request(type, sort)) }
    }

    private fun request(type: String, sort: String): List<MediaItem> {
        val query = """
            query(${ '$' }type: MediaType, ${ '$' }sort: [MediaSort], ${ '$' }page: Int, ${ '$' }perPage: Int) {
              Page(page: ${ '$' }page, perPage: ${ '$' }perPage) {
                media(type: ${ '$' }type, sort: ${ '$' }sort) {
                  id
                  title { userPreferred romaji english }
                  coverImage { large }
                  bannerImage
                  description(asHtml: false)
                  episodes
                  chapters
                  averageScore
                  trailer { id site }
                }
              }
            }
        """.trimIndent()
        val variables = JSONObject().apply {
            put("type", type)
            put("sort", org.json.JSONArray().put(sort))
            put("page", 1)
            put("perPage", 12)
        }
        val body = JSONObject().apply { put("query", query); put("variables", variables) }
        val connection = (URL(ANILIST_GRAPHQL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            if (connection.responseCode !in 200..299) error("AniList returned HTTP ${connection.responseCode}")
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val media = JSONObject(response).getJSONObject("data").getJSONObject("Page").getJSONArray("media")
            buildList {
                for (index in 0 until media.length()) {
                    val item = media.getJSONObject(index)
                    val title = item.getJSONObject("title").let { titles ->
                        titles.optString("userPreferred").ifBlank { titles.optString("english") }.ifBlank { titles.optString("romaji") }
                    }
                    val trailer = item.optJSONObject("trailer")
                    add(MediaItem(item.getInt("id"), title, item.getJSONObject("coverImage").optString("large"), item.optString("bannerImage"), item.optString("description"), trailer?.let { t -> if (t.optString("site") == "youtube") "https://www.youtube.com/watch?v=${t.optString("id")}" else null }, item.optInt("episodes").takeIf { it > 0 }, item.optInt("chapters").takeIf { it > 0 }, item.optInt("averageScore").takeIf { it > 0 }))
                }
            }
        } finally {
            connection.disconnect()
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { KumonyApp(onLogin = ::launchAniListLogin) }
    }

    private fun launchAniListLogin() {
        val uri = Uri.parse("https://anilist.co/api/v2/oauth/authorize?client_id=$ANILIST_CLIENT_ID&redirect_uri=${Uri.encode(ANILIST_REDIRECT_URI)}&response_type=code")
        startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}

@Composable
private fun KumonyApp(onLogin: () -> Unit, vm: MainViewModel = viewModel()) {
    var accentIndex by rememberSaveable { mutableIntStateOf(0) }
    val accents = listOf(Color(0xFFBFA7FF), Color(0xFF7DD3FC), Color(0xFFFF9BCB), Color(0xFF8FE3B0), Color(0xFFFFC477), Color(0xFFE5A8FF))
    KumonyTheme(accent = accents[accentIndex]) {
        var tab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
        var mode by rememberSaveable { mutableStateOf(MediaMode.ANIME) }
        val configuration = LocalConfiguration.current
        val tablet = configuration.screenWidthDp >= 600
        val details = vm.selectedItem
        if (details != null) {
            DetailScreen(details, onBack = vm::closeDetails)
            return@KumonyTheme
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = { if (!tablet) BottomNav(tab) { tab = it } }
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding)) {
                if (tablet) Rail(tab) { tab = it }
                when (tab) {
                    AppTab.DASHBOARD -> DashboardScreen(mode, { mode = it; vm.load(it) }, vm)
                    AppTab.LIBRARY -> PlaceholderScreen("Library", "Your saved anime and manga will appear here.")
                    AppTab.MORE -> MoreScreen(onLogin, accentIndex) { accentIndex = it }
                }
            }
        }
    }
}

@Composable
private fun DashboardScreen(mode: MediaMode, onMode: (MediaMode) -> Unit, vm: MainViewModel) {
    val sections = if (mode == MediaMode.ANIME) vm.animeSections else vm.mangaSections
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Kumony", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                Text("Discover your next favorite", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(30.dp))
        }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(MediaMode.ANIME to "Anime", MediaMode.MANGA to "Manga").forEach { (item, label) ->
                if (item == mode) Button(onClick = { onMode(item) }) { Text(label) }
                else OutlinedButton(onClick = { onMode(item) }) { Text(label) }
            }
        }
        if (vm.error != null) Text(vm.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
        if (vm.isLoading && sections.isEmpty()) Text("Loading AniList…", modifier = Modifier.padding(20.dp))
        LazyColumn(contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            items(sections) { section -> SectionRow(section) { vm.open(it) } }
        }
    }
}

@Composable
private fun SectionRow(section: MediaSection, onClick: (MediaItem) -> Unit) {
    Column {
        Text(section.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(section.items) { item ->
                Card(Modifier.width(150.dp).clickable { onClick(item) }, shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column {
                        AsyncImage(item.cover, contentDescription = item.title, modifier = Modifier.fillMaxWidth().height(210.dp), contentScale = ContentScale.Crop)
                        Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(item: MediaItem, onBack: () -> Unit) {
    val context = LocalContext.current
    var progress by rememberSaveable { mutableIntStateOf(0) }
    var showProgress by remember { mutableStateOf(false) }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        item {
            Box {
                if (item.banner.isNotBlank()) AsyncImage(item.banner, contentDescription = null, modifier = Modifier.fillMaxWidth().height(230.dp), contentScale = ContentScale.Crop)
                IconButton(onClick = onBack, modifier = Modifier.padding(12.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = .8f), CircleShape)) { Icon(Icons.Default.ArrowBack, "Back") }
            }
        }
        item {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AsyncImage(item.cover, item.title, Modifier.size(120.dp, 175.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${item.episodes ?: item.chapters ?: 0} ${if (item.episodes != null) "episodes" else "chapters"}")
                        item.score?.let { Text("★ ${it / 10.0}") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { showProgress = true }) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Watch / Continue") }
                    OutlinedButton(onClick = { showProgress = true }) { Text("Progress") }
                }
                item.trailerUrl?.let { url ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }) {
                        ListItem(headlineContent = { Text("Trailer") }, supportingContent = { Text("Open official trailer") }, leadingContent = { Icon(Icons.Default.PlayArrow, null) })
                    }
                }
                Text("About", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(item.description.ifBlank { "No description is available yet." }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { AssistChip(onClick = {}, label = { Text("AniList") }); AssistChip(onClick = {}, label = { Text("Source") }) }
            }
        }
    }
    if (showProgress) ProgressDialog(progress, item.episodes ?: item.chapters ?: 0, { progress = it }, { showProgress = false })
}

@Composable
private fun ProgressDialog(progress: Int, total: Int, onProgress: (Int) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableStateOf(progress.toString()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Progress") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Status")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())) { listOf("Watching", "Planning", "Completed", "Paused", "Dropped").forEach { TextButton(onClick = {}) { Text(it) } } }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { val next = ((value.toIntOrNull() ?: 0) - 1).coerceAtLeast(0); onProgress(next); value = next.toString() }) { Icon(Icons.Default.Remove, "Decrease") }
                OutlinedTextField(value = value, onValueChange = { input -> value = input.filter(Char::isDigit).take(5) }, label = { Text("Progress / $total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { val next = ((value.toIntOrNull() ?: 0) + 1).coerceAtMost(total); onProgress(next); value = next.toString() }) { Icon(Icons.Default.Add, "Increase") }
            }
        }
    }, confirmButton = { Button(onClick = { onProgress((value.toIntOrNull() ?: 0).coerceIn(0, total)); onDismiss() }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun MoreScreen(onLogin: () -> Unit, accentIndex: Int, onAccent: (Int) -> Unit) {
    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("More", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold) }
        item { Button(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("Sign in with AniList") } }
        item { ListItem(headlineContent = { Text("Extensions") }, supportingContent = { Text("Anime and manga sources") }, leadingContent = { Icon(Icons.Default.LibraryAdd, null) }, trailingContent = { Icon(Icons.Default.Settings, null) }) }
        item { Text("Appearance", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
        item { Text("Theme color") }
        item { Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())) { listOf(Color(0xFFBFA7FF), Color(0xFF7DD3FC), Color(0xFFFF9BCB), Color(0xFF8FE3B0), Color(0xFFFFC477), Color(0xFFE5A8FF)).forEachIndexed { index, color -> Box(Modifier.size(48.dp).clip(CircleShape).background(color).clickable { onAccent(index) }, contentAlignment = Alignment.Center) { if (index == accentIndex) Text("✓", color = Color.Black) } } } }
        item { Text("Extensions will expose Installed, Download, and Add URL tabs in the next implementation pass.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun BottomNav(tab: AppTab, onTab: (AppTab) -> Unit) {
    NavigationBar(windowInsets = WindowInsets.navigationBars) { listOf(AppTab.DASHBOARD to (Icons.Default.Home to "Dashboard"), AppTab.LIBRARY to (Icons.Default.PlayArrow to "Library"), AppTab.MORE to (Icons.Default.MoreHoriz to "More")).forEach { (item, iconLabel) -> NavigationBarItem(selected = tab == item, onClick = { onTab(item) }, icon = { Icon(iconLabel.first, iconLabel.second) }, label = { Text(iconLabel.second) }) } }
}

@Composable
private fun Rail(tab: AppTab, onTab: (AppTab) -> Unit) {
    NavigationRail { listOf(AppTab.DASHBOARD to (Icons.Default.Home to "Dashboard"), AppTab.LIBRARY to (Icons.Default.PlayArrow to "Library"), AppTab.MORE to (Icons.Default.MoreHoriz to "More")).forEach { (item, iconLabel) -> NavigationRailItem(selected = tab == item, onClick = { onTab(item) }, icon = { Icon(iconLabel.first, iconLabel.second) }, label = { Text(iconLabel.second) }) } }
}

@Composable
private fun PlaceholderScreen(title: String, message: String) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(title, style = MaterialTheme.typography.headlineLarge); Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
