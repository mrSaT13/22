package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.*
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
    Dashboard, Library, SmartMixes, Server
}

@Composable
fun NavidromeAppContent(
    viewModel: MusicPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val server by viewModel.serverState.collectAsState()
    val currentSong by viewModel.currentSong.collectAsState()
    val language by viewModel.language.collectAsState() // bind language changes
    val isOledMode by viewModel.isOledMode.collectAsState()
    val activeArtistDetail by viewModel.activeArtistDetail.collectAsState()
    val activeAlbumDetail by viewModel.activeAlbumDetail.collectAsState()
    
    val isColdStartCompleted by viewModel.isColdStartCompleted.collectAsState()
    val songs by viewModel.songsState.collectAsState()
    
    var currentTab by remember { mutableStateOf(Tab.Dashboard) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

    val appBgColor = if (isOledMode) Color.Black else MaterialTheme.colorScheme.background
    val containerBgColor = if (isOledMode) Color.Black else MaterialTheme.colorScheme.surface

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(appBgColor)
    ) {
        if (server == null) {
            SubsonicLoginScreen(viewModel = viewModel)
        } else if (!isColdStartCompleted && songs.isNotEmpty()) {
            OnboardingScreen(viewModel = viewModel)
        } else {
            Scaffold(
                containerColor = appBgColor,
                bottomBar = {
                    Column {
                        if (currentSong != null) {
                            MiniPlayer(
                                viewModel = viewModel,
                                onClick = { isPlayerExpanded = true }
                            )
                        }
                        
                        NavigationBar(
                            containerColor = containerBgColor,
                            tonalElevation = 8.dp
                        ) {
                            NavigationBarItem(
                                selected = currentTab == Tab.Dashboard,
                                onClick = { currentTab = Tab.Dashboard },
                                label = { Text(Loc.t("dashboard")) },
                                icon = { Icon(Icons.Filled.Dashboard, contentDescription = "Dashboard") }
                            )
                            NavigationBarItem(
                                selected = currentTab == Tab.Library,
                                onClick = { currentTab = Tab.Library },
                                label = { Text(Loc.t("library")) },
                                icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = "Library") }
                            )
                            NavigationBarItem(
                                selected = currentTab == Tab.SmartMixes,
                                onClick = { currentTab = Tab.SmartMixes },
                                label = { Text(Loc.t("smart_mixes")) },
                                icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = "Smart Mixes") }
                            )
                            NavigationBarItem(
                                selected = currentTab == Tab.Server,
                                onClick = { currentTab = Tab.Server },
                                label = { Text(Loc.t("server")) },
                                icon = { Icon(Icons.Filled.Dns, contentDescription = "Server Settings") }
                            )
                        }
                    }
                }
            ) { paddingValues ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(appBgColor)
                        .padding(paddingValues)
                ) {
                    when (currentTab) {
                        Tab.Dashboard -> DashboardScreen(viewModel = viewModel, onTabSelect = { currentTab = it })
                        Tab.Library -> LibraryScreen(viewModel = viewModel)
                        Tab.SmartMixes -> SmartMixesScreen(viewModel = viewModel)
                        Tab.Server -> ServerScreen(viewModel = viewModel)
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

            // Artist Profile Page Overlay
            activeArtistDetail?.let { artistName ->
                ArtistDetailOverlay(
                    viewModel = viewModel,
                    artistName = artistName,
                    onDismiss = { viewModel.showArtistDetail(null) }
                )
            }

            // Album Detail Page Overlay
            activeAlbumDetail?.let { albumName ->
                AlbumDetailOverlay(
                    viewModel = viewModel,
                    albumName = albumName,
                    onDismiss = { viewModel.showAlbumDetail(null) }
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
            val syncProgress by viewModel.syncProgress.collectAsState()
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    val welcomeMsg = if (server?.isDemo == true) {
                        if (Loc.currentLang.value == "RU") "Добро пожаловать!" else "Welcome!"
                    } else {
                        val nameStr = server?.username ?: "Explorer"
                        if (Loc.currentLang.value == "RU") "С возвращением, $nameStr!" else "Welcome back, $nameStr!"
                    }
                    Text(
                        text = welcomeMsg,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = if (server?.isDemo == true) Loc.t("running_demo") else "${Loc.t("connected_to")} ${server?.username}",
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

            if (isSyncing) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            RoundedCornerShape(16.dp)
                        ),
                    colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.05f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (Loc.currentLang.value == "RU") "Синхронизация библиотеки..." else "Syncing music catalog...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MintSecondary
                            )
                            Text(
                                text = "$syncProgress%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        
                        LinearProgressIndicator(
                            progress = syncProgress.toFloat() / 100f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = MintSecondary,
                            trackColor = Color.White.copy(alpha = 0.15f)
                        )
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
                            text = Loc.t("smart_mix_generator"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                    }

                    Text(
                        text = Loc.t("smart_mix_desc"),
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
                        placeholder = { Text(Loc.t("mix_placeholder")) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.LightGray
                        ),
                        singleLine = true
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(text = Loc.t("suggestions"), fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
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
                            Text(Loc.t("create_smart_mix"), fontWeight = FontWeight.Bold, color = Color.Black)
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
                        text = Loc.t("recent_albums"),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    TextButton(onClick = { onTabSelect(Tab.Library) }) {
                        Text(Loc.t("view_all"), color = MintSecondary)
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
                                        viewModel.showAlbumDetail(song.album)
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
                    text = Loc.t("top_artists"),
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
                                        viewModel.showArtistDetail(song.artist)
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
            text = Loc.t("smart_mixes"),
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        Text(
            text = Loc.t("smart_mixes_desc_detail"),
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
                        Loc.t("no_mixes_yet"),
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        Loc.t("head_to_dashboard"),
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
                                        text = "${Loc.t("prompt")}: \"${mix.prompt}\"",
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

    val remoteSongs by viewModel.remoteSearchSongs.collectAsState()
    val isRemoteSearching by viewModel.isRemoteSearching.collectAsState()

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
                    Text(Loc.t("clear_filter"), color = MintSecondary, fontSize = 12.sp)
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
            placeholder = { Text(Loc.t("search_placeholder")) },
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
            listOf(Loc.t("all_songs"), Loc.t("albums"), Loc.t("artists"), Loc.t("favorites")).forEachIndexed { index, name ->
                Tab(
                    selected = activeTab == index,
                    onClick = { activeTab = index },
                    text = { Text(name.uppercase(), fontSize = 13.sp, fontWeight = FontWeight.Bold) }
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
                    if (filteredSongs.isEmpty() && remoteSongs.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(Loc.t("no_tracks"), color = Color.Gray)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize().testTag("songs_list")
                        ) {
                            if (filteredSongs.isNotEmpty()) {
                                item {
                                    Text(
                                        text = Loc.t("cached_tracks").uppercase(),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MintSecondary,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                items(filteredSongs) { song ->
                                    SongRow(
                                        song = song,
                                        isFavorite = favorites.contains(song.id),
                                        onPlay = {
                                            viewModel.setPlayQueue(filteredSongs)
                                            viewModel.playSong(song)
                                        },
                                        onFavoriteToggle = {
                                            viewModel.playSong(song)
                                            viewModel.toggleFavorite()
                                        }
                                    )
                                }
                            }

                            if (searchQuery.isNotBlank()) {
                                item {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                                    ) {
                                        Text(
                                            text = Loc.t("subsonic_remote_matches").uppercase(),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = IndigoPrimary
                                        )
                                        if (isRemoteSearching) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = IndigoPrimary)
                                        }
                                    }
                                }

                                if (remoteSongs.isEmpty() && !isRemoteSearching) {
                                    item {
                                        Text(
                                            text = Loc.t("no_remote_results"),
                                            fontSize = 12.sp,
                                            color = Color.Gray,
                                            modifier = Modifier.padding(vertical = 4.dp)
                                        )
                                    }
                                } else {
                                    items(remoteSongs) { remoteSong ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(CosmicSurfaceVariant.copy(alpha = 0.4f))
                                                .clickable {
                                                    viewModel.playRemoteSong(remoteSong)
                                                }
                                                .padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(IndigoPrimary.copy(alpha = 0.3f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Filled.CloudDownload, "Remote", tint = IndigoPrimary, modifier = Modifier.size(24.dp))
                                            }
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    remoteSong.title,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${remoteSong.artist ?: "Unknown"} • ${remoteSong.album ?: "Unknown"}",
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
                    }
                }
                1 -> { // Albums Grid
                    if (uniqueAlbums.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(Loc.t("no_albums"), color = Color.Gray)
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
                                                    viewModel.showAlbumDetail(albumSong.album)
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
                            Text(Loc.t("no_artists"), color = Color.Gray)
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
                                            viewModel.showArtistDetail(artistSong.artist)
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
fun AudioQualityBadge(song: CachedSong) {
    val text = remember(song) {
        when (song.id) {
            "demo_1" -> "FLAC • Lossless • 44.1kHz"
            "demo_2" -> "MP3 • 320kbps • Stereo"
            "demo_3" -> "WAV • Hi-Res • 96kHz"
            "demo_4" -> "AAC • 256kbps • Dolby"
            else -> "MP3 • 320kbps • HQ"
        }
    }
    
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 4.dp)
            .background(Color.Gray.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = if (song.isLocalMock) Icons.Filled.CloudDone else Icons.Filled.Wifi,
            contentDescription = if (song.isLocalMock) "Cached" else "Streaming",
            tint = if (song.isLocalMock) MintSecondary else IndigoPrimary,
            modifier = Modifier.size(10.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.LightGray
        )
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
            AudioQualityBadge(song = song)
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
                val frac = (progress.toFloat() / song.duration.coerceAtLeast(1)).coerceIn(0f, 1f)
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

        if (isPlaying) {
            SmallMiniWave()
            Spacer(modifier = Modifier.width(8.dp))
        }

        IconButton(onClick = { viewModel.togglePlayPause() }) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play/Pause",
                tint = Color.White
            )
        }

        IconButton(onClick = { viewModel.skipNext() }) {
            Icon(Icons.Filled.SkipNext, contentDescription = "Skip Next", tint = Color.White)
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

    var showLyrics by remember { mutableStateOf(false) }
    var showPlayQueue by remember { mutableStateOf(false) }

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
                Row {
                    IconButton(onClick = { showLyrics = !showLyrics }) {
                        Icon(
                            imageVector = if (showLyrics) Icons.Filled.TextSnippet else Icons.Outlined.TextSnippet,
                            contentDescription = "Show Lyrics",
                            tint = if (showLyrics) MintSecondary else Color.White
                        )
                    }
                    IconButton(onClick = { showPlayQueue = true }) {
                        Icon(Icons.Filled.QueueMusic, contentDescription = "Queue", tint = Color.White)
                    }
                }
            }

            if (showLyrics) {
                val lyrics by viewModel.lyricsState.collectAsState()
                val isLyricsLoading by viewModel.isLyricsLoading.collectAsState()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 12.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLyricsLoading) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MintSecondary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Generating Smart Lyrics...", color = Color.LightGray, fontSize = 13.sp)
                        }
                    } else if (lyrics != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            lyrics!!.split("\n").forEach { line ->
                                val cleanedLine = line.replace(Regex("\\[\\d+:\\d+\\]"), "").trim()
                                val isTimeCode = line.contains("[") && line.contains("]")
                                val color = if (isTimeCode) MintSecondary else Color.White
                                val weight = if (isTimeCode) FontWeight.SemiBold else FontWeight.Normal
                                val size = if (isTimeCode) 15.sp else 14.sp
                                
                                if (cleanedLine.isNotEmpty()) {
                                    Text(
                                        text = cleanedLine,
                                        color = color,
                                        fontWeight = weight,
                                        fontSize = size,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    } else {
                        Text("No lyrics available.", color = Color.Gray)
                    }
                }
            } else {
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
            }

            // Waveform equalizer simulation
            SoundwaveVisualizer(isPlaying = isPlaying)

            // Dynamic Audio Properties Display card (Symfonium details!)
            Card(
                colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(if (currentTrack.isLocalMock) MintSecondary.copy(alpha = 0.2f) else IndigoPrimary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (currentTrack.isLocalMock) "CACHED" else "STREAM",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (currentTrack.isLocalMock) MintSecondary else IndigoPrimary
                        )
                    }

                    Text(
                        text = when (currentTrack.id) {
                            "demo_1" -> "FLAC | 16-bit | 1041 kbps | 44.1 kHz"
                            "demo_2" -> "MP3 | CBR | 320 kbps | Stereo"
                            "demo_3" -> "WAV | Uncompressed | 24-bit | 96.0 kHz"
                            "demo_4" -> "AAC | VBR | 256 kbps | Dolby Atmos"
                            else -> "MP3 | 320 kbps | Subsonic Transcode"
                        },
                        fontSize = 10.sp,
                        color = Color.LightGray,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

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
                val totalDuration = maxOf(1f, currentTrack.duration.toFloat())
                val clampedProgress = progress.toFloat().coerceIn(0f, totalDuration)
                Slider(
                    value = clampedProgress,
                    onValueChange = { viewModel.seekTo(it.toInt()) },
                    valueRange = 0f..totalDuration,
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
                // Individual Dislike button for ML teaching
                IconButton(onClick = { viewModel.dislikeSong(currentTrack) }) {
                    Icon(
                        imageVector = Icons.Filled.ThumbDown,
                        contentDescription = "Dislike and Skip",
                        tint = Color(0xFFEF4444).copy(alpha = 0.85f),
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

                // Individual Like button for ML teaching
                IconButton(onClick = { viewModel.likeSong(currentTrack) }) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "Like and Train ML",
                        tint = if (isLiked) MintSecondary else Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Active Play Queue overlay dialog (Symfonium interactive list!)
        if (showPlayQueue) {
            val playQueue by viewModel.playQueue.collectAsState()
            
            AlertDialog(
                onDismissRequest = { showPlayQueue = false },
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Active Play Queue", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showPlayQueue = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.LightGray)
                        }
                    }
                },
                text = {
                    Box(modifier = Modifier.height(350.dp).fillMaxWidth()) {
                        if (playQueue.isEmpty()) {
                            Text("No tracks queued.", color = Color.Gray, modifier = Modifier.align(Alignment.Center))
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(playQueue) { queueSong ->
                                    val isCurrent = queueSong.id == currentTrack.id
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCurrent) IndigoPrimary.copy(alpha = 0.2f) else Color.Transparent)
                                            .clickable {
                                                viewModel.playSong(queueSong)
                                            }
                                            .padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = queueSong.coverArtUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(4.dp)),
                                            contentScale = ContentScale.Crop
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = queueSong.title,
                                                fontSize = 13.sp,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isCurrent) MintSecondary else Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = queueSong.artist,
                                                fontSize = 10.sp,
                                                color = Color.LightGray,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (isCurrent) {
                                            Icon(Icons.Filled.Hearing, contentDescription = null, tint = MintSecondary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                containerColor = CosmicSurface,
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}

@Composable
fun ServerScreen(
    viewModel: MusicPlayerViewModel
) {
    val server by viewModel.serverState.collectAsState()
    val songs by viewModel.songsState.collectAsState()
    val favorites by viewModel.favoritesState.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()

    val isAutoDjEnabled by viewModel.isAutoDjEnabled.collectAsState()
    val autoDjMode by viewModel.autoDjMode.collectAsState()

    val totalSongs = songs.size
    val totalAlbums = songs.distinctBy { it.album }.size
    val totalArtists = songs.distinctBy { it.artist }.size
    val totalFavorites = favorites.size

    val lastSyncText = remember(server) {
        server?.let {
            val format = java.text.SimpleDateFormat("dd MMM yyyy HH:mm:ss", java.util.Locale.getDefault())
            format.format(java.util.Date(it.lastSyncTime))
        } ?: "Never"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Server Configuration",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = "Manage your Subsonic connection & intelligent mixing engines",
                fontSize = 13.sp,
                color = Color.LightGray
            )
        }

        // Server Connection Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (server?.isDemo == true) "Demo Playground Server" else "Primary Server Connection",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = server?.url ?: "No Server Connected",
                                fontSize = 12.sp,
                                color = MintSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }

                        // Connected indicator dot
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(if (server != null) MintSecondary else Color.Red, CircleShape)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("USERNAME", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text(server?.username ?: "-", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("API CLIENT", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                            Text("Subsonic 1.16.1", fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("LAST SYNCHRONIZED", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                    Text(lastSyncText, fontSize = 13.sp, color = Color.White)

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { viewModel.syncLibrary() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                            enabled = !isSyncing
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Now", fontSize = 13.sp)
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.logout() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Red),
                            border = BorderStroke(1.dp, Color.Red.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Disconnect", fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Library Statistics
        item {
            Column {
                Text(
                    text = "Library Statistics",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatBox(value = "$totalSongs", label = "Tracks", icon = Icons.Filled.MusicNote, modifier = Modifier.weight(1f))
                    StatBox(value = "$totalAlbums", label = "Albums", icon = Icons.Filled.Album, modifier = Modifier.weight(1f))
                    StatBox(value = "$totalArtists", label = "Artists", icon = Icons.Filled.Person, modifier = Modifier.weight(1f))
                    StatBox(value = "$totalFavorites", label = "Starred", icon = Icons.Filled.Star, modifier = Modifier.weight(1f))
                }
            }
        }

        // Auto-DJ Global Tuning Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(BorderStroke(1.dp, if (isAutoDjEnabled) MintSecondary.copy(alpha = 0.5f) else Color.Transparent), RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Hearing, contentDescription = null, tint = MintSecondary)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Auto-DJ Mixing Engine", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                Text("Keeps the music looping with predictions", fontSize = 11.sp, color = Color.Gray)
                            }
                        }
                        Switch(
                            checked = isAutoDjEnabled,
                            onCheckedChange = { viewModel.toggleAutoDj() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MintSecondary,
                                checkedTrackColor = MintSecondary.copy(alpha = 0.3f)
                            )
                        )
                    }

                    if (isAutoDjEnabled) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Divider(color = Color.Gray.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "SELECTION ALGORITHM",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Gray,
                            letterSpacing = 1.5.sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        MusicPlayerViewModel.AutoDjMode.values().forEach { mode ->
                            val isSelected = autoDjMode == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setAutoDjMode(mode) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.setAutoDjMode(mode) },
                                    colors = RadioButtonDefaults.colors(selectedColor = MintSecondary)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = mode.label,
                                        fontSize = 14.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) Color.White else Color.LightGray
                                    )
                                    val desc = when (mode) {
                                        MusicPlayerViewModel.AutoDjMode.Similar -> "Appends songs belonging to similar genres / artists."
                                        MusicPlayerViewModel.AutoDjMode.Favorites -> "Prioritizes your starred / high-rotation catalog."
                                        MusicPlayerViewModel.AutoDjMode.Random -> "Shuffles entirely randomized tracks from your server."
                                        MusicPlayerViewModel.AutoDjMode.AI -> "Utilizes Gemini 3.5-Flash to craft professional transitions."
                                    }
                                    Text(desc, fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Cache Management
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Local Play Directory", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("$totalSongs audio files prepared locally", fontSize = 11.sp, color = Color.Gray)
                    }
                    TextButton(
                        onClick = { viewModel.syncLibrary() }
                    ) {
                        Text("Rebuild Cache", color = MintSecondary)
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun StatBox(
    value: String,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = CosmicSurfaceVariant.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = IndigoPrimary.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(label, fontSize = 9.sp, color = Color.LightGray, fontWeight = FontWeight.Medium)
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
    
    val phase1 by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = if (isPlaying) 55f else 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phase1"
    )

    val phase2 by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = if (isPlaying) 35f else 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 580, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phase2"
    )

    val phase3 by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = if (isPlaying) 45f else 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 710, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "phase3"
    )

    val heights = listOf(
        phase1, phase2, phase3, phase1 * 0.8f, phase2 * 1.2f,
        phase3 * 0.9f, phase1 * 1.1f, phase2 * 0.7f, phase3 * 1.3f, phase1 * 0.95f
    )

    Row(
        modifier = modifier
            .height(70.dp)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEach { heightVal ->
            val finalHeight = maxOf(4f, heightVal)
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(finalHeight.dp)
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

@Composable
fun ArtistDetailOverlay(
    viewModel: MusicPlayerViewModel,
    artistName: String,
    onDismiss: () -> Unit
) {
    val songs by viewModel.songsState.collectAsState()
    val artistSongs = remember(songs, artistName) {
        songs.filter { it.artist.equals(artistName, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .clickable(enabled = false, onClick = {}) // prevent dismiss on card tap
                .border(BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f)), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            colors = CardDefaults.cardColors(containerColor = CosmicSurface),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artistName,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${artistSongs.size} ${Loc.t("all_songs").lowercase()}",
                            fontSize = 13.sp,
                            color = MintSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bio section
                Text(
                    text = "BIOGRAPHY / BIO",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "This artist is a renowned voice on your Subsonic stream. kumaFlow AI maps this artist under highly relevant smart tags, letting listeners fully enjoy high fidelity lossless playbacks on dynamic queues.",
                    fontSize = 13.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Justify,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                Button(
                    onClick = {
                        if (artistSongs.isNotEmpty()) {
                            viewModel.setPlayQueue(artistSongs)
                            viewModel.playSong(artistSongs.first())
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    enabled = artistSongs.isNotEmpty()
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(Loc.t("play_all"), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = Loc.t("all_songs").uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (artistSongs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No songs found for this artist.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(artistSongs) { song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CosmicSurfaceVariant.copy(alpha = 0.4f))
                                    .clickable {
                                        viewModel.setPlayQueue(artistSongs)
                                        viewModel.playSong(song)
                                        onDismiss()
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = song.coverArtUrl,
                                    contentDescription = song.title,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        song.album,
                                        fontSize = 11.sp,
                                        color = Color.LightGray
                                    )
                                }
                                Icon(Icons.Filled.PlayCircle, null, tint = MintSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumDetailOverlay(
    viewModel: MusicPlayerViewModel,
    albumName: String,
    onDismiss: () -> Unit
) {
    val songs by viewModel.songsState.collectAsState()
    val albumSongs = remember(songs, albumName) {
        songs.filter { it.album.equals(albumName, ignoreCase = true) }
    }
    val albumArtist = remember(albumSongs) {
        albumSongs.firstOrNull()?.artist ?: "Unknown Artist"
    }
    val coverArtUrl = remember(albumSongs) {
        albumSongs.firstOrNull()?.coverArtUrl
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .clickable(enabled = false, onClick = {})
                .border(BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f)), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)),
            colors = CardDefaults.cardColors(containerColor = CosmicSurface),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = coverArtUrl,
                            contentDescription = albumName,
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CosmicSurfaceVariant),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = albumName,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = albumArtist,
                                fontSize = 14.sp,
                                color = Color.LightGray
                            )
                            Text(
                                text = "${albumSongs.size} ${Loc.t("all_songs").lowercase()}",
                                fontSize = 12.sp,
                                color = MintSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.LightGray)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (albumSongs.isNotEmpty()) {
                            viewModel.setPlayQueue(albumSongs)
                            viewModel.playSong(albumSongs.first())
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                    shape = RoundedCornerShape(12.dp),
                    enabled = albumSongs.isNotEmpty()
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(Loc.t("play_all"), fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = Loc.t("all_songs").uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (albumSongs.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No songs found for this album.", color = Color.Gray)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(albumSongs) { index, song ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CosmicSurfaceVariant.copy(alpha = 0.4f))
                                    .clickable {
                                        viewModel.setPlayQueue(albumSongs)
                                        viewModel.playSong(song)
                                        onDismiss()
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(MintSecondary.copy(alpha = 0.1f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MintSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        song.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                    Text(
                                        song.artist,
                                        fontSize = 11.sp,
                                        color = Color.LightGray
                                    )
                                }
                                Icon(Icons.Filled.PlayCircle, null, tint = MintSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Old-school iPhone-style Glassmorphism Modifier Extension
 */
fun Modifier.glassmorphic(
    backgroundColor: Color = Color.White.copy(alpha = 0.09f),
    borderColor: Color = Color.White.copy(alpha = 0.15f),
    cornerRadius: Float = 20f
) = this.then(
    Modifier
        .background(
            color = backgroundColor,
            shape = RoundedCornerShape(cornerRadius.dp)
        )
        .border(
            width = 1.dp,
            color = borderColor,
            shape = RoundedCornerShape(cornerRadius.dp)
        )
)

@Composable
fun SmallMiniWave() {
    val infiniteTransition = rememberInfiniteTransition(label = "mini_wave")
    val h1 by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(tween(350, easing = LinearEasing), RepeatMode.Reverse),
        label = "h1"
    )
    val h2 by infiniteTransition.animateFloat(
        initialValue = 6f,
        targetValue = 20f,
        animationSpec = infiniteRepeatable(tween(450, easing = LinearEasing), RepeatMode.Reverse),
        label = "h2"
    )
    val h3 by infiniteTransition.animateFloat(
        initialValue = 3f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(280, easing = LinearEasing), RepeatMode.Reverse),
        label = "h3"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(24.dp)
    ) {
        Box(modifier = Modifier.width(3.dp).height(h1.dp).background(MintSecondary, RoundedCornerShape(1.dp)))
        Box(modifier = Modifier.width(3.dp).height(h2.dp).background(MintSecondary, RoundedCornerShape(1.dp)))
        Box(modifier = Modifier.width(3.dp).height(h3.dp).background(MintSecondary, RoundedCornerShape(1.dp)))
    }
}

@Composable
fun OnboardingScreen(
    viewModel: MusicPlayerViewModel
) {
    val songs by viewModel.songsState.collectAsState()
    val selectedArtists by viewModel.coldStartSelectedArtists.collectAsState()
    
    val artistList = remember(songs) {
        songs.map { it.artist }.distinct().sortedBy { it.lowercase() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020617))
    ) {
        // Aesthetic ambient glow in top corner
        Box(
            modifier = Modifier
                .size(400.dp)
                .align(Alignment.TopEnd)
                .alpha(0.12f)
                .background(Brush.radialGradient(listOf(MintSecondary, Color.Transparent)))
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Spacer(modifier = Modifier.height(20.dp))
                
                Text(
                    text = if (Loc.currentLang.value == "RU") "Ваши музыкальные предпочтения" else "Your Music Preferences",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 36.sp
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = if (Loc.currentLang.value == "RU") {
                        "Отметьте любимых исполнителей сердечком, чтобы ИИ построил вашу персональную умную волну «Моя Волна»."
                    } else {
                        "Choose your favorite artists with a heart icon to train your personal AI stream (\"My Wave\")."
                    },
                    color = Color.LightGray,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = if (Loc.currentLang.value == "RU") "ДОСТУПНЫЕ ИСПОЛНИТЕЛИ" else "AVAILABLE ARTISTS",
                    color = Color.Gray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (artistList.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (Loc.currentLang.value == "RU") "Нет исполнителей для выбора. Пожалуйста, синхронизируйте библиотеку!" else "No artists available. Sync library on the dashboard!",
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(artistList) { artist ->
                            val isSelected = selectedArtists.contains(artist)
                            
                            // High-end glassmorphic choice card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassmorphic(
                                        backgroundColor = if (isSelected) MintSecondary.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f),
                                        borderColor = if (isSelected) MintSecondary.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                                        cornerRadius = 16f
                                    )
                                    .clickable { viewModel.toggleColdStartArtist(artist) }
                                    .padding(14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = artist,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    
                                    Icon(
                                        imageVector = if (isSelected) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = "Select Artist",
                                        tint = if (isSelected) MintSecondary else Color.LightGray,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // High-fidelity glowing action setup button
            Button(
                onClick = { viewModel.completeColdStart() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(top = 12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IndigoPrimary),
                shape = RoundedCornerShape(16.dp),
                enabled = artistList.isNotEmpty()
            ) {
                Text(
                    text = if (Loc.currentLang.value == "RU") "Запустить Мою Волну" else "Launch My Wave",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}
