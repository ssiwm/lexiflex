package com.engapp.lexiflow.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.engapp.lexiflow.data.local.TrackWithProgress
import com.engapp.lexiflow.ui.components.AppleCard
import com.engapp.lexiflow.ui.components.AppleChevronRow
import com.engapp.lexiflow.ui.components.AppleLargeHeader
import com.engapp.lexiflow.ui.components.AppleSubHeader
import com.engapp.lexiflow.ui.components.AppleSystemColors
import com.engapp.lexiflow.ui.components.CefrBadge
import com.engapp.lexiflow.ui.components.PillTag
import com.engapp.lexiflow.ui.i18n.LocalAppLang
import com.engapp.lexiflow.ui.i18n.TrackLocalization
import com.engapp.lexiflow.ui.i18n.tr
import com.engapp.lexiflow.ui.theme.KnownGreen
import com.engapp.lexiflow.ui.theme.LexiTheme
import com.engapp.lexiflow.ui.viewmodel.LexiViewModel

@Composable
fun TracksScreen(
    viewModel: LexiViewModel,
    onOpenTrack: (String) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val tracks by viewModel.activeTracksWithProgress.collectAsStateWithLifecycle()
    val activeBand by viewModel.activeLevelBand.collectAsStateWithLifecycle()
    var showCreateDialog by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val isApple = LexiTheme.isApple

    val builtIn = remember(tracks) { tracks.filter { it.track.isBuiltIn } }
    val custom = remember(tracks) { tracks.filter { !it.track.isBuiltIn } }

    Scaffold(
        containerColor = LexiTheme.colors.bg,
        contentWindowInsets = if (isApple) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        floatingActionButton = {
            if (!isApple) {
                FloatingActionButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = tr("Utwórz własną listę", "Create custom list"))
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = if (isApple) 0.dp else 8.dp, bottom = if (isApple) 24.dp else 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isApple) {
                item {
                    AppleLargeHeader(
                        title = tr("Ścieżki", "Tracks"),
                        horizontalPaddingDp = 0
                    ) {
                        IconButton(onClick = { showCreateDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = tr("Nowa lista", "New list"), tint = AppleSystemColors.blueTint())
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = tr("Ustawienia", "Settings"), tint = AppleSystemColors.blueTint())
                        }
                    }
                }
            }
            item {
                if (isApple) {
                    AppleSubHeader(tr("ŚCIEŻKI ${activeBand.badge}", "${activeBand.badge} TRACKS"), modifier = Modifier.padding(start = 0.dp, end = 0.dp))
                } else {
                    Text(
                        text = tr("ŚCIEŻKI ${activeBand.badge}", "CURATED ${activeBand.badge} TRACKS"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            items(builtIn, key = { it.track.id }) { twp ->
                TrackCard(twp = twp, onClick = { onOpenTrack(twp.track.id) })
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                if (isApple) {
                    AppleSubHeader(tr("MOJE LISTY", "MY LISTS"), modifier = Modifier.padding(start = 0.dp, end = 0.dp))
                } else {
                    Text(
                        text = tr("MOJE WŁASNE LISTY", "MY CUSTOM LISTS"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (custom.isEmpty()) {
                item {
                    if (isApple) {
                        AppleCard {
                            AppleChevronRow(
                                title = tr("Nowa własna lista", "New custom list"),
                                leadingIcon = Icons.Default.Add,
                                iconTint = AppleSystemColors.blueTint(),
                                onClick = { showCreateDialog = true }
                            )
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCreateDialog = true },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Text(tr("Utwórz swoją pierwszą listę", "Create your first personal list"), style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    tr(
                                        "Grupuj słownictwo z książek, podcastów, artykułów lub rozmów o pracę — z importem masowym.",
                                        "Group vocabulary from books, podcasts, articles, or job interviews — supports bulk import."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                items(custom, key = { it.track.id }) { twp ->
                    TrackCard(twp = twp, onClick = { onOpenTrack(twp.track.id) })
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        var desc by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(tr("Nowa własna lista", "New Custom List")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(tr("Nazwa listy", "List title")) },
                        placeholder = { Text(tr("np. Artykuły prasowe, Rozmowy o pracę", "e.g. Editorial Articles, Tech Interviews")) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text(tr("Opis (opcjonalnie)", "Description (optional)")) }
                    )
                }
            },
            confirmButton = {
                com.engapp.lexiflow.ui.components.ApplePrimaryButton(
                    onClick = {
                        viewModel.createCustomTrack(title, desc)
                        showCreateDialog = false
                    },
                    enabled = title.isNotBlank()
                ) { Text(tr("Utwórz", "Create")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(tr("Anuluj", "Cancel")) }
            }
        )
    }
}

@Composable
private fun TrackCard(twp: TrackWithProgress, onClick: () -> Unit) {
    val icon: ImageVector = when (twp.track.iconName) {
        "business_center" -> Icons.Default.BusinessCenter
        "school" -> Icons.Default.School
        "newspaper" -> Icons.Default.Newspaper
        "psychology" -> Icons.Default.Psychology
        "forum" -> Icons.Default.Forum
        "bolt" -> Icons.Default.Bolt
        "bookmark" -> Icons.Default.Bookmark
        else -> Icons.Default.AutoAwesome
    }
    val progress = if (twp.totalCount > 0) {
        twp.knownCount.toFloat() / twp.totalCount
    } else 0f
    val isApple = LexiTheme.isApple
    val lc = LexiTheme.colors

    val trackContent: @Composable () -> Unit = {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    val iconTint = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.onPrimaryContainer
                    Surface(
                        color = if (isApple) iconTint.copy(alpha = if (lc.isDark) 0.18f else 0.12f) else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Text(
                        text = twp.track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = lc.textPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CefrBadge(twp.track.levelRange)
                    if (isApple) {
                        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = lc.textMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (!isApple) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = TrackLocalization.localizedDescription(twp.track, LocalAppLang.current),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isApple) 4.dp else 6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = if (isApple) AppleSystemColors.blueTint() else KnownGreen,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = tr("${twp.knownCount}/${twp.totalCount}", "${twp.knownCount}/${twp.totalCount}"),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                if (!isApple) {
                    PillTag(
                        text = tr("${twp.knownCount} znanych", "${twp.knownCount} known"),
                        containerColor = KnownGreen.copy(alpha = 0.14f),
                        contentColor = LexiTheme.colors.accentGreenText
                    )
                }
                PillTag(
                    text = tr("${twp.learningCount} w nauce", "${twp.learningCount} learning"),
                    containerColor = if (isApple) AppleSystemColors.blueTint().copy(alpha = 0.12f) else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (isApple) AppleSystemColors.blueTint() else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
    if (isApple) {
        AppleCard(onClick = onClick) { trackContent() }
    } else {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.24f))
        ) {
            trackContent()
        }
    }
}
