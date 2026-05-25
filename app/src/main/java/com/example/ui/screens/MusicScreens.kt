package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.database.CachedSong
import com.example.data.database.NavidromeServer
import com.example.data.database.SmartMix
import com.example.ui.theme.*
import com.example.ui.viewmodel.MusicPlayerViewModel
import kotlinx.coroutines.launch

enum class Tab {
    Dashboard, Library, SmartMixes
}

@Composable
fun NavidromeAppContent(
    viewModel: MusicPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val server by viewModel.serverState.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    
    var currentTab by remember { mutableStateOf(Tab.Dashboard) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (server == null) {
            SubsonicLoginScreen(viewModel = viewModel)
        } else {
            Scaffold(
                bottomBar = {
                    Column {
                        // Persistent Mini Player above the primary navigation bar
                        if (currentSong != null) {
                            MiniPlayer(
                                viewModel = viewModel,
                                onClick = { isPlayerExpanded = true }
                            )
                        }
                        
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 8.dp
                        ) {
                            NavigationBarItem(
                                selected = currentTab == Tab.Dashboard,
                                onClick = { currentTab = Tab.Dashboard },
                                label = { Text("Dashboard") },
                                icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Dashboard") }
                            )
                            NavigationBarItem(
                                selected = currentTab == Tab.Library,
                                onClick = { currentTab = Tab.Library },
                                label = { Text("Library") },
                                icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library") }
                            )
                            NavigationBarItem(
                                selected = currentTab == Tab.SmartMixes,
                                onClick = { currentTab = Tab.SmartMixes },
                                label = { Text("Smart Mixes") },
                                icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = "Smart Mixes") }
                            )
                        }
                    }
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                ) {
                    when (currentTab) {
                        Tab.Dashboard -> DashboardScreen(viewModel = viewModel, onTabSelect = { currentTab = it })
                        Tab.Library -> LibraryScreen(viewModel = viewModel)
                        Tab.SmartMixes -> SmartMixesScreen(viewModel = viewModel)
                    }
                }
            }

            // Expanded Full Player Screen
            AnimatedVisibility(
                visible = isPlayerExpanded,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                FullPlayerScreen(
                    viewModel = viewModel,
                    onCollapse = { isPlayerExpanded = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubsonicLoginScreen(
    viewModel: MusicPlayerViewModel
) {
    var serverUrl by remember { mutableStateOf("https://demo.navidrome.org") }
    var username by remember { mutableStateOf("demo") }
    var password by remember { mutableStateOf("demo") }
    var loginError by remember { mutableStateOf<String?>(null) }
    
    val isSyncing by viewModel.isSyncing.collectAsState()
    val focusManager = LocalFocusManager.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0F172A),
                            Color(0xFF020617)
                        )
                    )
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Record Logo
            val infiniteTransition = rememberInfiniteTransition(label = "spin")
            val rotationAngle by infiniteTransition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(12000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "rotation"
            )

            Box(
                modifier = Modifier
                    .size(120.dp)
                    .rotate(rotationAngle)
                    .drawBehind {
                        // outer ring
                        drawCircle(Brush.radialGradient(listOf(IndigoPrimary, Color.Black)), radius = size.minDimension / 2)
                        // record tracks
                        for (i in 1..4) {
                            drawCircle(
                                color = Color.Gray.copy(alpha = 0.2f),
                                radius = (size.minDimension / 2) * (i * 0.2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MintSecondary,
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Navidrome Player",
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = "Connect your Subsonic library & explore smart mixes",
                fontSize = 14.sp,
                color = Color.LightGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 32.dp)
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "SERVER CREDENTIALS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MintSecondary,
                        letterSpacing = 1.5.sp
                    )

                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("Server URL") },
                        placeholder = { Text("https://your-navidrome-domain") },
                        leadingIcon = { Icon(Icons.Filled.Dns, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("server_url_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        )
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth().testTag("username_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        )
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password / Token") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("password_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        )
                    )

                    if (loginError != null) {
                        Text(
                            text = loginError!!,
                            color = MaterialTheme.colorScheme.error,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            loginError = null
                            if (serverUrl.isBlank() || username.isBlank() || password.isBlank()) {
                                loginError = "Please fill in all server login fields."
                                return@Button
                            }
                            viewModel.login(serverUrl, username, password) { success ->
                                if (!success) {
                                    loginError = "Connection failed. Please check your credentials or Server URL."
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                        enabled = !isSyncing
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                        } else {
                            Text("Connect to Server", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Divider(color = Color.Gray.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))

                    OutlinedButton(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.connectDemo()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("demo_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MintSecondary),
                        border = BorderStroke(1.dp, MintSecondary),
                        enabled = !isSyncing
                    ) {
                        Icon(Icons.Filled.PlayCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Connect with Demo Server", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(
    viewModel: MusicPlayerViewModel,
    onTabSelect: (Tab) -> Unit
) {
    val songs by viewModel.songsState.collectAsState()
    val server by viewModel.serverState.collectAsState()
    val smartMixes by viewModel.smartMixesState.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    var mixPrompt by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    // Extract unique albums and artists
    val albums = remember(songs) {
        songs.distinctBy { it.album }.take(10)
    }
    val artists = remember(songs) {
        songs.distinctBy { it.artist }.take(10)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Welcome, Explorer!",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (server?.isDemo == true) "Running in Demo Playground Mode" else "Connected to ${server?.username}",
                        fontSize = 13.sp,
                        color = Color.LightGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { viewModel.syncLibrary() },
                        enabled = !isSyncing
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Sync, contentDescription = "Sync Library", tint = MintSecondary)
                        }
                    }

                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.Filled.Logout, contentDescription = "Logout", tint = Color.LightGray)
                    }
                }
            }
        }

        // Smart Mix AI input Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        BorderStroke(1.dp, Brush.linearGradient(listOf(IndigoPrimary, MintSecondary))),
                        RoundedCornerShape(24.dp)
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MintSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SMART MIX GENERATOR",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                    }

                    Text(
                        text = "Tell the AI your desired music mood or genre concept, and watch a playlist compile from your server library.",
                        fontSize = 12.sp,
                        color = Color.LightGray,
                        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                    )

                    OutlinedTextField(
                        value = mixPrompt,
                        onValueChange = { mixPrompt = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mix_prompt_input"),
                        placeholder = { Text("e.g. Dreamy lofi beats to study to, ambient electro synth") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Suggestion Chip Row
                    Text(text = "SUGGESTIONS", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Late night drive", "Lofi focus beats", "Acoustic coffee", "Cosmic beats").forEach { promptTag ->
                            SuggestionChip(
                                onClick = { mixPrompt = promptTag },
                                label = { Text(promptTag, fontSize = 11.sp) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            if (mixPrompt.isNotBlank()) {
                                viewModel.generateSmartMix(mixPrompt) { success ->
                                    if (success) {
                                        mixPrompt = ""
                                        onTabSelect(Tab.SmartMixes)
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_mix_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MintSecondary),
                        shape = RoundedCornerShape(12.dp),
                        enabled = mixPrompt.isNotBlank() && !isSyncing
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(20.dp))
                        } else {
                            Text("Create Smart Mix", fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
            }
        }

        // Horizontal Albums Row
        item {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Albums",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    TextButton(onClick = { onTabSelect(Tab.Library) }) {
                        Text("View all", color = MintSecondary)
                    }
                }

                if (albums.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No songs synced yet. Click sync above!", color = Color.Gray)
                    }
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(albums) { song ->
                            Column(
                                modifier = Modifier
                                    .width(130.dp)
                                    .clickable {
                                        viewModel.selectAlbum(song.album)
                                        onTabSelect(Tab.Library)
                                    }
                            ) {
                                AsyncImage(
                                    model = song.coverArtUrl,
                                    contentDescription = song.album,
                                    modifier = Modifier
                                        .size(130.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(CosmicSurface),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = song.album,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = song.artist,
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Horizontal Artists Row
        item {
            Column {
                Text(
                    text = "Top Artists",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                if (artists.isEmpty()) {
                    Text("No artists available.", color = Color.Gray)
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(artists) { song ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(30.dp))
                                    .background(CosmicSurfaceVariant)
                                    .clickable {
                                        viewModel.selectArtist(song.artist)
                                        onTabSelect(Tab.Library)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(IndigoPrimary, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Person, null, modifier = Modifier.size(14.dp), tint = Color.White)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = song.artist,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SmartMixesScreen(
    viewModel: MusicPlayerViewModel
) {
    val smartMixes by viewModel.smartMixesState.collectAsState()
    val songs by viewModel.songsState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "AI Smart Mixes",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = "Your custom themes crafted intelligently by the model",
            fontSize = 13.sp,
            color = Color.LightGray,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        if (smartMixes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(60.dp), tint = Color.Gray)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "No Smart Mixes created yet.",
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        "Head to the dashboard to compile your first custom track blend!",
                        color = Color.Gray,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 40.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(smartMixes) { mix ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = mix.title,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Prompt: \"${mix.prompt}\"",
                                        fontSize = 11.sp,
                                        color = MintSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.playSmartMix(mix) },
                                    modifier = Modifier
                                        .background(IndigoPrimary, CircleShape)
                                        .size(36.dp)
                                ) {
                                    Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            
                            Text(
                                text = mix.explanation,
                                fontSize = 12.sp,
                                color = Color.LightGray,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    viewModel: MusicPlayerViewModel
) {
    val songs by viewModel.songsState.collectAsState()
    val favorites by viewModel.favoritesState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedAlbum by viewModel.selectedAlbum.collectAsState()
    val selectedArtist by viewModel.selectedArtist.collectAsState()

    var activeTab by remember { mutableStateOf(0) } // 0 = Songs, 1 = Albums, 2 = Artists, 3 = Favorites

    // Filter list
    val filteredSongs = remember(songs, searchQuery, selectedAlbum, selectedArtist, activeTab, favorites) {
        var base = songs
        if (activeTab == 3) {
            base = base.filter { favorites.contains(it.id) }
        }
        if (selectedAlbum != null) {
            base = base.filter { it.album == selectedAlbum }
        }
        if (selectedArtist != null) {
            base = base.filter { it.artist == selectedArtist }
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.lowercase()
            base = base.filter {
                it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                (it.genre?.lowercase()?.contains(q) ?: false)
            }
        }
        base
    }

    val uniqueAlbums = remember(songs) {
        songs.distinctBy { it.album }
    }
    
    val uniqueArtists = remember(songs) {
        songs.distinctBy { it.artist }
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Spacer(modifier = Modifier.height(8.dp))
        
        // Active Filter Banner if selected artist/album
        if (selectedArtist != null || selectedAlbum != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(IndigoPrimary.copy(alpha = 0.2f))
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (selectedArtist != null) "Artist: $selectedArtist" else "Album: $selectedAlbum",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = {
                        viewModel.selectArtist(null)
                        viewModel.selectAlbum(null)
                    },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Clear Filter", color = MintSecondary, fontSize = 12.sp)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.updateSearchQuery(it) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("library_search_input"),
            placeholder = { Text("Search songs, artists, albums...") },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color.LightGray) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                        Icon(Icons.Filled.Clear, null, tint = Color.LightGray)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.LightGray
            ),
            singleLine = true
        )

        ScrollableTabRow(
            selectedTabIndex = activeTab,
            containerColor = Color.Transparent,
            contentColor = Color.White,
            edgePadding = 20.dp,
            divider = {}
        ) {
            listOf("ALL SONGS", "ALBUMS", "ARTISTS", "FAVORITES").forEachIndexed { index, name ->
                Tab(
                    selected = activeTab == index,
                    onClick = { activeTab = index },
                    text = { Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp)
        ) {
            when (activeTab) {
                0, 3 -> { // All Songs / Favorites
                    if (filteredSongs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No tracks found.", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize().testTag("songs_list")
                        ) {
                            items(filteredSongs) { song ->
                                SongRow(
                                    song = song,
                                    isFavorite = favorites.contains(song.id),
                                    onPlay = {
                                        viewModel.setPlayQueue(filteredSongs)
                                        viewModel.playSong(song)
                                    },
                                    onFavoriteToggle = {
                                        viewModel.playSong(song) // set active or trigger
                                        viewModel.toggleFavorite()
                                    }
                                )
                            }
                        }
                    }
                }
                1 -> { // Albums Grid
                    if (uniqueAlbums.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No albums synced yet.", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Manual pseudo grid of rows of 2 elements
                            val chunkedAlbums = uniqueAlbums.chunked(2)
                            items(chunkedAlbums) { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    rowItems.forEach { albumSong ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    viewModel.selectAlbum(albumSong.album)
                                                    activeTab = 0
                                                }
                                        ) {
                                            AsyncImage(
                                                model = albumSong.coverArtUrl,
                                                contentDescription = albumSong.album,
                                                modifier = Modifier
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(CosmicSurface),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                albumSong.album,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                albumSong.artist,
                                                color = Color.LightGray,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Box(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> { // Artists Scroller
                    if (uniqueArtists.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No artists synced yet.", color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uniqueArtists) { artistSong ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CosmicSurface)
                                        .clickable {
                                            viewModel.selectArtist(artistSong.artist)
                                            activeTab = 0
                                        }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(IndigoPrimary, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Person, null, tint = Color.White)
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(
                                        artistSong.artist,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SongRow(
    song: CachedSong,
    isFavorite: Boolean,
    onPlay: () -> Unit,
    onFavoriteToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CosmicSurface)
            .clickable { onPlay() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.coverArtUrl,
            contentDescription = null,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(CosmicSurfaceVariant),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = song.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${song.artist} • ${song.album}",
                fontSize = 11.sp,
                color = Color.LightGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = formatDuration(song.duration),
            fontSize = 12.sp,
            color = Color.Gray,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        IconButton(onClick = onFavoriteToggle) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = "Favorite",
                tint = if (isFavorite) MintSecondary else Color.LightGray
            )
        }
    }
}

@Composable
fun MiniPlayer(
    viewModel: MusicPlayerViewModel,
    onClick: () -> Unit
) {
    val currentSong by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progress by viewModel.currentProgress.collectAsState()

    val song = currentSong ?: return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(Color(0xFF1E293B).copy(alpha = 0.95f))
            .clickable { onClick() }
            .drawBehind {
                // Bottom thin progress line
                val frac = progress.toFloat() / song.duration.coerceAtLeast(1)
                drawLine(
                    color = MintSecondary,
                    start = Offset(0f, size.height),
                    end = Offset(size.width * frac, size.height),
                    strokeWidth = 4f
                )
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = song.coverArtUrl,
            contentDescription = null,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp)),
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                fontSize = 11.sp,
                color = Color.LightGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = { viewModel.togglePlayPause() }) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play/Pause",
                tint = Color.White
            )
        }

        IconButton(onClick = { viewModel.skipNext() }) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Skip Next",
                tint = Color.White
            )
        }
    }
}

@Composable
fun FullPlayerScreen(
    viewModel: MusicPlayerViewModel,
    onCollapse: () -> Unit
) {
    val song by viewModel.currentSong.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val progress by viewModel.currentProgress.collectAsState()
    val isLiked by viewModel.likedState.collectAsState()

    val currentTrack = song ?: return

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030712))
    ) {
        // Blur Background
        AsyncImage(
            model = currentTrack.coverArtUrl,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .blur(80.dp)
                .alpha(0.35f),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Collapse", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Text(
                    text = currentTrack.album,
                    color = Color.LightGray,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 20.dp),
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = { /* Queue list or options */ }) {
                    Icon(Icons.Filled.QueueMusic, contentDescription = "Queue", tint = Color.White)
                }
            }

            // Big Album Art Cover with Vinyl Spinning rotation animation
            val transition = rememberInfiniteTransition(label = "vinyl")
            val angle by transition.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(18000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "angle"
            )

            Box(
                modifier = Modifier
                    .size(280.dp)
                    .rotate(if (isPlaying) angle else 0f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(6.dp, Color.DarkGray, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = currentTrack.coverArtUrl,
                    contentDescription = currentTrack.title,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                // Center pinhole of a record
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF0F172A), CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                )
            }

            // Waveform equalizer simulation
            SoundwaveVisualizer(isPlaying = isPlaying)

            // Info Section
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentTrack.title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = currentTrack.artist,
                    fontSize = 16.sp,
                    color = MintSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Progress Slider
            Column(modifier = Modifier.fillMaxWidth()) {
                Slider(
                    value = progress.toFloat(),
                    onValueChange = { viewModel.seekTo(it.toInt()) },
                    valueRange = 0f..currentTrack.duration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MintSecondary,
                        activeTrackColor = MintSecondary,
                        inactiveTrackColor = Color.Gray.copy(alpha = 0.5f)
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = formatDuration(progress), fontSize = 12.sp, color = Color.LightGray)
                    Text(text = formatDuration(currentTrack.duration), fontSize = 12.sp, color = Color.LightGray)
                }
            }

            // Playback controls row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.toggleFavorite() }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = "Favorite",
                        tint = if (isLiked) MintSecondary else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                IconButton(onClick = { viewModel.skipPrevious() }) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(42.dp))
                }

                Box(
                    modifier = Modifier
                        .background(IndigoPrimary, CircleShape)
                        .size(72.dp)
                        .clickable { viewModel.togglePlayPause() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }

                IconButton(onClick = { viewModel.skipNext() }) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(42.dp))
                }

                IconButton(onClick = { /* Shuffle/Repeat indicator simulation */ }) {
                    Icon(Icons.Outlined.Shuffle, contentDescription = "Shuffle", tint = Color.LightGray, modifier = Modifier.size(26.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Animated Soundwave Visualizer drawing neat custom bars on a Canvas!
 */
@Composable
fun SoundwaveVisualizer(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "music_waves")
    
    // Animate wave lines heights
    val animations = (1..10).map { index ->
        infiniteTransition.animateFloat(
            initialValue = 8f,
            targetValue = if (isPlaying) (30 + (index % 3) * 15).toFloat() else 8f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = 350 + (index * 70),
                    easing = FastOutSlowInEasing
                ),
                repeatMode = RepeatMode.Reverse
            ),
            label = "wave_$index"
        )
    }

    Row(
        modifier = modifier
            .height(70.dp)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        animations.forEach { anim ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(anim.value.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MintSecondary)
            )
        }
    }
}

private fun formatDuration(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}
