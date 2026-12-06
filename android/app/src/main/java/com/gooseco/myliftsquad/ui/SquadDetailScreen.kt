package com.gooseco.myliftsquad.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gooseco.myliftsquad.data.db.Athlete
import com.gooseco.myliftsquad.data.db.CompetitionEntry
import androidx.compose.ui.platform.LocalUriHandler
import com.gooseco.myliftsquad.ui.viewmodel.AthleteSortOption
import com.gooseco.myliftsquad.ui.viewmodel.MetricPreference
import com.gooseco.myliftsquad.ui.viewmodel.OplSourcePreference
import com.gooseco.myliftsquad.ui.viewmodel.SecondaryMetricPreference
import com.gooseco.myliftsquad.ui.viewmodel.SquadDetailViewModel

private fun formatKg(value: Double): String =
    if (value % 1.0 == 0.0) "${value.toInt()} kg" else "${"%.1f".format(value)} kg"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SquadDetailScreen(
    squadId: Int,
    onBack: () -> Unit,
    onAddAthlete: () -> Unit,
    viewModel: SquadDetailViewModel = viewModel()
) {
    LaunchedEffect(squadId) {
        viewModel.init(squadId)
    }

    val squad by viewModel.squad.collectAsState()
    val athletes by viewModel.athletes.collectAsState()
    val refreshingAll by viewModel.refreshingAll.collectAsState()
    val competitionHistory by viewModel.competitionHistory.collectAsState()
    val historyLoading by viewModel.historyLoading.collectAsState()
    val historyError by viewModel.historyError.collectAsState()
    val maxFavouritesReached by viewModel.maxFavouritesReached.collectAsState()
    val squadFullError by viewModel.squadFullError.collectAsState()
    val favouriteCount by viewModel.favouriteCount.collectAsState()
    val shareCode by viewModel.shareCode.collectAsState()
    val shareLoading by viewModel.shareLoading.collectAsState()
    val shareError by viewModel.shareError.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val viewingAthlete by viewModel.viewingAthlete.collectAsState()

    val clipboardManager = LocalContext.current.getSystemService(android.content.ClipboardManager::class.java)

    var athleteOptions by remember { mutableStateOf<Athlete?>(null) }
    var athleteToDelete by remember { mutableStateOf<Athlete?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(maxFavouritesReached) {
        if (maxFavouritesReached) {
            snackbarHostState.showSnackbar("Maximum 3 favourites allowed.")
            viewModel.dismissMaxFavouritesMessage()
        }
    }

    LaunchedEffect(squadFullError) {
        if (squadFullError) {
            snackbarHostState.showSnackbar("Squads are limited to 30 athletes.")
            viewModel.dismissSquadFullError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = squad?.name ?: "Squad",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (athletes.isNotEmpty()) {
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort athletes",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                AthleteSortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = option.label,
                                                fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal,
                                                color = if (option == sortOption) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurface
                                            )
                                        },
                                        onClick = {
                                            viewModel.setSortOption(option)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (refreshingAll) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(20.dp)
                                .padding(end = 12.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else if (athletes.isNotEmpty()) {
                        if (shareLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(20.dp)
                                    .padding(end = 4.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            IconButton(onClick = { viewModel.shareSquad() }) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share squad",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.refreshAllAthletes() }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh all athletes",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddAthlete,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = "Add athlete",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        if (athletes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "No athletes yet",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Add your training partners and friends to start tracking their progress.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = onAddAthlete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Add an Athlete")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(athletes, key = { it.id }) { athlete ->
                    AthleteCard(
                        athlete = athlete,
                        onClick = {
                            viewModel.viewAthlete(athlete)
                        },
                        onLongPress = { athleteOptions = athlete }
                    )
                }
            }
        }
    }

    // Options sheet on long-press
    athleteOptions?.let { athlete ->
        val canFavourite = !athlete.isFavourite && favouriteCount < 3
        ModalBottomSheet(
            onDismissRequest = { athleteOptions = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = athlete.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
                )
                HorizontalDivider()
                if (canFavourite) {
                    BottomSheetActionRow(
                        icon = Icons.Filled.Star,
                        label = "Add to Favourites",
                        onClick = {
                            viewModel.toggleFavourite(athlete)
                            athleteOptions = null
                        }
                    )
                }
                if (athlete.isFavourite) {
                    BottomSheetActionRow(
                        icon = Icons.Filled.Star,
                        label = "Remove from Favourites",
                        onClick = {
                            viewModel.toggleFavourite(athlete)
                            athleteOptions = null
                        }
                    )
                }
                BottomSheetActionRow(
                    icon = Icons.Filled.Delete,
                    label = "Remove from Squad",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = {
                        athleteOptions = null
                        athleteToDelete = athlete
                    }
                )
            }
        }
    }

    // Remove confirmation dialog
    athleteToDelete?.let { athlete ->
        AlertDialog(
            onDismissRequest = { athleteToDelete = null },
            title = { Text("Remove athlete") },
            text = { Text("Remove ${athlete.name} from this squad?") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAthlete(athlete)
                    athleteToDelete = null
                }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { athleteToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Share code dialog
    shareCode?.let { code ->
        val qrBitmap = rememberQrBitmap(code)
        AlertDialog(
            onDismissRequest = { viewModel.dismissShareCode() },
            title = { Text("Share code") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    qrBitmap?.let { bitmap ->
                        Image(
                            bitmap = bitmap,
                            contentDescription = "QR Code",
                            modifier = Modifier.size(200.dp)
                        )
                    }
                    Text(
                        text = code,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Share this code with anyone to let them import your squad. It expires in 30 days.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    clipboardManager.setPrimaryClip(android.content.ClipData.newPlainText("Share code", code))
                    viewModel.dismissShareCode()
                }) {
                    Text("Copy code")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissShareCode() }) {
                    Text("Close")
                }
            }
        )
    }

    // Share error dialog
    shareError?.let { msg ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissShareCode() },
            title = { Text("Could not share squad") },
            text = { Text(msg) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissShareCode() }) { Text("OK") }
            }
        )
    }

    // Athlete detail sheet — uses viewingAthlete (derived from live Room flow) so
    // summary fields update in real-time after a refresh without needing to reopen.
    viewingAthlete?.let { athlete ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.clearViewingAthlete() },
            sheetState = sheetState
        ) {
            AthleteDetailSheet(
                athlete = athlete,
                history = competitionHistory,
                historyLoading = historyLoading,
                historyError = historyError,
                onRefresh = { viewModel.refreshAthleteHistory(athlete.slug) }
            )
        }
    }
}

private fun formatPoints(value: Double): String = "${"%.2f".format(value)} pts"

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AthleteCard(
    athlete: Athlete,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val metric by MetricPreference.flow.collectAsState()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongPress
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = athlete.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val metaParts = listOfNotNull(
                        athlete.federation,
                        athlete.gender,
                        athlete.weightClass,
                        athlete.equipment
                    )
                    if (metaParts.isNotEmpty()) {
                        val primary = MaterialTheme.colorScheme.primary
                        val secondary = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = buildAnnotatedString {
                                metaParts.forEachIndexed { index, part ->
                                    if (index > 0) withStyle(SpanStyle(color = secondary)) { append(" - ") }
                                    withStyle(SpanStyle(color = if (index == 0) primary else secondary)) { append(part) }
                                }
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val sbdParts = listOfNotNull(
                        athlete.bestSquat?.let { Pair("S", formatKg(it)) },
                        athlete.bestBench?.let { Pair("B", formatKg(it)) },
                        athlete.bestDeadlift?.let { Pair("D", formatKg(it)) }
                    )
                    if (sbdParts.isNotEmpty()) {
                        val primary = MaterialTheme.colorScheme.primary
                        val secondary = MaterialTheme.colorScheme.onSurfaceVariant
                        Text(
                            text = buildAnnotatedString {
                                sbdParts.forEachIndexed { index, (letter, value) ->
                                    if (index > 0) withStyle(SpanStyle(color = secondary)) { append("  ") }
                                    withStyle(SpanStyle(color = primary)) { append(letter) }
                                    withStyle(SpanStyle(color = secondary)) { append(" $value") }
                                }
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (athlete.isFavourite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Favourite",
                            tint = Color(0xFFFFD700),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    val secondaryInCard by SecondaryMetricPreference.flow.collectAsState()
                    Column(horizontalAlignment = Alignment.End) {
                        athlete.bestTotal?.let { v ->
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ) {
                                Text(
                                    text = formatKg(v),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (secondaryInCard == SecondaryMetricPreference.GL) {
                            athlete.bestGlPoints?.let { v ->
                                Text(
                                    text = formatPoints(v),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (secondaryInCard == SecondaryMetricPreference.DOTS) {
                            athlete.bestDots?.let { v ->
                                Text(
                                    text = "${"%.2f".format(v)} dots",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}

@Composable
internal fun AthleteDetailSheet(
    athlete: Athlete,
    history: List<CompetitionEntry>,
    historyLoading: Boolean,
    historyError: String?,
    onRefresh: () -> Unit
) {
    // Use the source the data was actually fetched from — not the current setting
    val athleteSource = athlete.dataSource ?: OplSourcePreference.flow.value
    val isIpf = athleteSource == OplSourcePreference.IPF
    val sourceColor = if (isIpf) Color(0xFFFDB93E) else Color(0xFFFB3640)
    val sourceLabel = if (isIpf) "OpenIPF" else "OpenPowerlifting"
    val profileUrl = if (isIpf) "https://www.openipf.org/u/${athlete.slug}"
                     else "https://www.openpowerlifting.org/u/${athlete.slug}"
    val uriHandler = LocalUriHandler.current

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = athlete.name,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val subtitle = listOfNotNull(athlete.federation, athlete.country)
                            .joinToString(" · ")
                        if (subtitle.isNotEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        val meta = listOfNotNull(
                            athlete.gender?.let { if (it == "M") "Male" else "Female" },
                            athlete.weightClass?.let { "$it kg" },
                            athlete.equipment
                        ).joinToString(" · ")
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "↗ $sourceLabel",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = sourceColor,
                            modifier = Modifier
                                .background(sourceColor.copy(alpha = 0.15f), shape = RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .clickable { uriHandler.openUri(profileUrl) }
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        enabled = !historyLoading
                    ) {
                        if (historyLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh competition history",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Best lifts",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                val secondaryInDetail by SecondaryMetricPreference.flow.collectAsState()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LiftStat(label = "Squat", value = athlete.bestSquat)
                    LiftStat(label = "Bench", value = athlete.bestBench)
                    LiftStat(label = "Deadlift", value = athlete.bestDeadlift)
                    LiftStat(label = "Total", value = athlete.bestTotal)
                    if (secondaryInDetail == SecondaryMetricPreference.GL) {
                        athlete.bestGlPoints?.let { gl ->
                            LiftStat(label = "GL Pts", value = gl,
                                formatter = { v -> "${"%.2f".format(v)}" })
                        }
                    }
                    if (secondaryInDetail == SecondaryMetricPreference.DOTS) {
                        athlete.bestDots?.let { dots ->
                            LiftStat(label = "Dots", value = dots,
                                formatter = { v -> "${"%.2f".format(v)}" })
                        }
                    }
                }

                athlete.lastCompDate?.let { date ->
                    Spacer(Modifier.height(20.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Last competition",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = date,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Competition history",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            }
        }

        when {
            historyLoading && history.isEmpty() -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            historyError != null && history.isEmpty() -> item {
                Text(
                    text = historyError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
            history.isEmpty() -> item {
                Text(
                    text = "No competitions found.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
            else -> items(history) { entry ->
                CompetitionEntryRow(entry = entry)
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun CompetitionEntryRow(entry: CompetitionEntry) {
    val secondary by SecondaryMetricPreference.flow.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.meetName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val location = listOfNotNull(entry.meetTown, entry.meetCountry).joinToString(", ")
                val subtitle = listOfNotNull(
                    entry.federation,
                    location.takeIf { it.isNotEmpty() }
                ).joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val meta = listOfNotNull(entry.equipment, entry.division).joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = entry.date,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                entry.place?.let { place ->
                    Text(
                        text = "Place: $place",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            LiftStat(label = "SQ", value = entry.best3SquatKg)
            LiftStat(label = "BP", value = entry.best3BenchKg)
            LiftStat(label = "DL", value = entry.best3DeadliftKg)
            LiftStat(label = "Total", value = entry.totalKg, formatter = ::formatKg)
            if (secondary == SecondaryMetricPreference.GL) {
                entry.glPoints?.let { gl ->
                    LiftStat(label = "GL Pts", value = gl,
                        formatter = { v -> "${"%.2f".format(v)}" })
                }
            }
            if (secondary == SecondaryMetricPreference.DOTS) {
                entry.dots?.let { dots ->
                    LiftStat(label = "Dots", value = dots,
                        formatter = { v -> "${"%.2f".format(v)}" })
                }
            }
        }
    }
}

@Composable
private fun LiftStat(
    label: String,
    value: Double?,
    highlight: Boolean = false,
    formatter: (Double) -> String = ::formatKg
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (value != null) formatter(value) else "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoChip(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(0.dp)
    )
}
