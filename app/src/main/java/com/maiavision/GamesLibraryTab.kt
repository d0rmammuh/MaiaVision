package com.maiavision

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maiavision.data.local.GamePlatform
import com.maiavision.data.local.GameTimeClass
import com.maiavision.data.local.SavedAnalysisDigest
import com.maiavision.data.local.SavedGameRecord
import com.maiavision.data.local.SyncAccountRecord
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Eloholic-style Games Library tab (`isharghura/eloholic/src/pages/Games.tsx` & `GameRow.tsx`).
 * Imports from Chess.com & Lichess, saves permanently in local SQLite phone storage,
 * and launches 1-tap full analysis in the Review tab (NO chessboard).
 */
@Composable
internal fun GamesLibraryTab(
    games: List<SavedGameRecord>,
    analyses: Map<String, SavedAnalysisDigest>,
    accounts: List<SyncAccountRecord>,
    isSyncing: Boolean,
    syncStatusMessage: String?,
    isWideLayout: Boolean,
    uiLanguageBn: Boolean,
    onAddAndSyncAccount: (GamePlatform, String) -> Unit,
    onSyncAllAccounts: () -> Unit,
    onDeleteAccount: (String) -> Unit,
    onOpenGameForAnalysis: (SavedGameRecord) -> Unit,
    onDeleteGame: (String) -> Unit,
    onImportPgnToLibrary: (String) -> Unit,
    onExportBackupToClipboard: () -> Unit,
    onImportBackupFromClipboard: () -> Unit
) {
    val pal = LocalMvPalette.current
    val haptics = LocalHapticFeedback.current

    var searchQuery by remember { mutableStateOf("") }
    var timeFilter by remember { mutableStateOf<GameTimeClass?>(null) }
    var resultFilter by remember { mutableStateOf<String?>(null) } // null, "win", "loss", "draw"
    var platformFilter by remember { mutableStateOf<GamePlatform?>(null) }
    var showAddAccount by remember(accounts.isEmpty()) { mutableStateOf(accounts.isEmpty()) }
    var newAccountPlatform by remember { mutableStateOf(GamePlatform.CHESSCOM) }
    var newAccountUsername by remember { mutableStateOf("") }
    var showPastePgn by remember { mutableStateOf(false) }
    var pgnInput by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }

    val filteredGames = remember(games, searchQuery, timeFilter, resultFilter, platformFilter) {
        val q = searchQuery.trim().lowercase()
        games.filter { g ->
            val tcOk = timeFilter == null || g.timeClass == timeFilter
            val resOk = resultFilter == null || g.userResult == resultFilter
            val platOk = platformFilter == null || g.platform == platformFilter
            val qOk = q.isEmpty() ||
                g.whiteName.lowercase().contains(q) ||
                g.blackName.lowercase().contains(q) ||
                g.opening.lowercase().contains(q) ||
                g.eco.lowercase().contains(q)
            tcOk && resOk && platOk && qOk
        }
    }

    val pageSize = 50
    val visibleGames = remember(filteredGames, page) {
        filteredGames.take(page * pageSize)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // ── Top Bar: Title + Sync All + Add Account + Paste PGN + Backup ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (uiLanguageBn) "সেভড গেমস (${games.size})" else "Saved Games (${games.size})",
                    color = pal.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (uiLanguageBn) "ফোন মেমোরিতে স্থায়ীভাবে সেভড • ট্যাপ করে অ্যানালাইসিস করো"
                    else "Stored locally on device • Tap any game to review",
                    color = pal.textMuted,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            SmallActionChip(
                label = if (isSyncing) (if (uiLanguageBn) "সিঙ্ক হচ্ছে..." else "Syncing...")
                else (if (uiLanguageBn) "সিঙ্ক" else "Sync"),
                icon = Icons.Rounded.Refresh,
                accent = pal.primary,
                enabled = !isSyncing && accounts.isNotEmpty(),
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSyncAllAccounts()
                }
            )
            SmallActionChip(
                label = if (uiLanguageBn) "অ্যাকাউন্ট" else "Account",
                icon = Icons.Rounded.Add,
                accent = pal.secondary,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showAddAccount = !showAddAccount
                }
            )
            SmallActionChip(
                label = "PGN",
                icon = Icons.Rounded.ContentPaste,
                accent = pal.textSecondary,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showPastePgn = !showPastePgn
                }
            )
        }

        // ── Connected Accounts Strip + Backup actions ──
        if (accounts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                accounts.forEach { acc ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(pal.cardSurface)
                            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(99.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (acc.platform == GamePlatform.CHESSCOM) Color(0xFF76A03A) else Color(0xFF38BDF8))
                        )
                        Text(
                            text = "${acc.username} (${acc.platform.label})",
                            color = pal.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove account",
                            tint = pal.textMuted,
                            modifier = Modifier
                                .size(13.dp)
                                .clickable { onDeleteAccount(acc.accountKey) }
                        )
                    }
                }
                SmallActionChip(
                    label = if (uiLanguageBn) "ব্যাকআপ কপি" else "Copy Backup",
                    icon = Icons.Rounded.Download,
                    accent = pal.textMuted,
                    onClick = onExportBackupToClipboard
                )
                SmallActionChip(
                    label = if (uiLanguageBn) "রিস্টোর" else "Restore",
                    icon = Icons.Rounded.ContentPaste,
                    accent = pal.textMuted,
                    onClick = onImportBackupFromClipboard
                )
            }
        }

        // ── Sync Status Banner ──
        if (isSyncing || !syncStatusMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pal.cardSurface)
                    .border(0.75.dp, pal.primary.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = pal.primary
                    )
                }
                Text(
                    text = syncStatusMessage ?: "Syncing games...",
                    color = pal.textSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ── Add Chess.com / Lichess Account Drawer ──
        if (showAddAccount) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.cardSurface)
                    .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterPill(
                        label = "Chess.com",
                        selected = newAccountPlatform == GamePlatform.CHESSCOM,
                        accent = Color(0xFF76A03A),
                        onClick = { newAccountPlatform = GamePlatform.CHESSCOM }
                    )
                    FilterPill(
                        label = "Lichess",
                        selected = newAccountPlatform == GamePlatform.LICHESS,
                        accent = Color(0xFF38BDF8),
                        onClick = { newAccountPlatform = GamePlatform.LICHESS }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newAccountUsername,
                        onValueChange = { newAccountUsername = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = if (newAccountPlatform == GamePlatform.CHESSCOM) "Chess.com username" else "Lichess username",
                                fontSize = 12.sp,
                                color = pal.textMuted
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pal.textPrimary,
                            unfocusedTextColor = pal.textPrimary,
                            focusedBorderColor = pal.primary,
                            unfocusedBorderColor = pal.subtleBorder
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (newAccountUsername.isNotBlank() && !isSyncing) pal.primary else pal.elevatedSurface)
                            .clickable(enabled = newAccountUsername.isNotBlank() && !isSyncing) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAddAndSyncAccount(newAccountPlatform, newAccountUsername.trim())
                                newAccountUsername = ""
                                showAddAccount = false
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = if (uiLanguageBn) "ইম্পোর্ট" else "Import",
                            color = if (newAccountUsername.isNotBlank() && !isSyncing) Color(0xFF081018) else pal.textMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ── Paste PGN to Local Library ──
        if (showPastePgn) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(pal.cardSurface)
                    .border(0.8.dp, pal.subtleBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = pgnInput,
                    onValueChange = { pgnInput = it },
                    minLines = 2,
                    maxLines = 4,
                    placeholder = { Text("Paste PGN to save to phone memory & review...", fontSize = 12.sp, color = pal.textMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = pal.textPrimary,
                        unfocusedTextColor = pal.textPrimary,
                        focusedBorderColor = pal.primary,
                        unfocusedBorderColor = pal.subtleBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    SmallActionChip(
                        label = if (uiLanguageBn) "সেভ ও অ্যানালাইসিস" else "Save & Review",
                        icon = Icons.Rounded.Add,
                        accent = pal.primary,
                        enabled = pgnInput.isNotBlank(),
                        onClick = {
                            onImportPgnToLibrary(pgnInput.trim())
                            pgnInput = ""
                            showPastePgn = false
                        }
                    )
                }
            }
        }

        // ── Search & Filter Controls ──
        OutlinedTextField(
            value = searchQuery,
            onValueChange = {
                searchQuery = it
                page = 1
            },
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = pal.textMuted, modifier = Modifier.size(16.dp))
            },
            placeholder = {
                Text(
                    text = if (uiLanguageBn) "প্লেয়ার বা ওপেনিং খুঁজো..." else "Search player or opening...",
                    fontSize = 12.sp,
                    color = pal.textMuted
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = pal.textPrimary,
                unfocusedTextColor = pal.textPrimary,
                focusedBorderColor = pal.primary,
                unfocusedBorderColor = pal.subtleBorder
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterPill("All", timeFilter == null, pal.primary) { timeFilter = null; page = 1 }
            listOf(GameTimeClass.BULLET, GameTimeClass.BLITZ, GameTimeClass.RAPID, GameTimeClass.DAILY).forEach { tc ->
                FilterPill(tc.label, timeFilter == tc, pal.primary) {
                    timeFilter = if (timeFilter == tc) null else tc
                    page = 1
                }
            }
            Spacer(Modifier.width(4.dp))
            FilterPill("Won", resultFilter == "win", Color(0xFF76A03A)) {
                resultFilter = if (resultFilter == "win") null else "win"; page = 1
            }
            FilterPill("Lost", resultFilter == "loss", Color(0xFFA62F2B)) {
                resultFilter = if (resultFilter == "loss") null else "loss"; page = 1
            }
            FilterPill("Draw", resultFilter == "draw", pal.textSecondary) {
                resultFilter = if (resultFilter == "draw") null else "draw"; page = 1
            }
            Spacer(Modifier.width(4.dp))
            FilterPill("Chess.com", platformFilter == GamePlatform.CHESSCOM, Color(0xFF76A03A)) {
                platformFilter = if (platformFilter == GamePlatform.CHESSCOM) null else GamePlatform.CHESSCOM; page = 1
            }
            FilterPill("Lichess", platformFilter == GamePlatform.LICHESS, Color(0xFF38BDF8)) {
                platformFilter = if (platformFilter == GamePlatform.LICHESS) null else GamePlatform.LICHESS; page = 1
            }
        }

        // ── Eloholic 6-Column Header (Wide / Tablet) ──
        if (isWideLayout && filteredGames.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TC", color = pal.textMuted, fontSize = 10.5.sp, modifier = Modifier.width(48.dp))
                Text("Players", color = pal.textMuted, fontSize = 10.5.sp, modifier = Modifier.weight(1f))
                Text("Result", color = pal.textMuted, fontSize = 10.5.sp, textAlign = TextAlign.Center, modifier = Modifier.width(56.dp))
                Text("Accuracy", color = pal.textMuted, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(64.dp))
                Text("Moves", color = pal.textMuted, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(46.dp))
                Text("Date", color = pal.textMuted, fontSize = 10.5.sp, textAlign = TextAlign.End, modifier = Modifier.width(60.dp))
                Spacer(Modifier.width(24.dp))
            }
        }

        // ── Game Rows List ──
        if (filteredGames.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (games.isEmpty()) {
                        if (uiLanguageBn) "এখনো কোনো গেম ইম্পোর্ট করা হয়নি।\nউপরে Chess.com বা Lichess ইউজারনেম দিয়ে ইম্পোর্ট করো।"
                        else "No saved games yet.\nAdd your Chess.com or Lichess username above to import."
                    } else {
                        if (uiLanguageBn) "এই ফিল্টারে কোনো গেম পাওয়া যায়নি।" else "No games match these filters."
                    },
                    color = pal.textMuted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(visibleGames, key = { it.id }) { game ->
                    EloholicGameRow(
                        game = game,
                        digest = analyses[game.id],
                        isWideLayout = isWideLayout,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenGameForAnalysis(game)
                        },
                        onDelete = { onDeleteGame(game.id) }
                    )
                }
                if (visibleGames.size < filteredGames.size) {
                    item(key = "load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(pal.cardSurface)
                                .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
                                .clickable { page++ }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Load more (${filteredGames.size - visibleGames.size} remaining)",
                                color = pal.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EloholicGameRow(
    game: SavedGameRecord,
    digest: SavedAnalysisDigest?,
    isWideLayout: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val pal = LocalMvPalette.current
    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.US) }
    val dateLabel = remember(game.dateMs) {
        if (game.dateMs > 0L) dateFmt.format(Date(game.dateMs)) else "—"
    }

    val (resSign, resColor) = when (game.userResult) {
        "win" -> "+" to Color(0xFF76A03A)
        "loss" -> "−" to Color(0xFFA62F2B)
        "draw" -> "=" to Color(0xFF9A9DA2)
        else -> "•" to pal.textMuted
    }
    val accVal = digest?.accuracyFor(game.userColor) ?: game.userPlatformAccuracy()
    val isLocalAnalyzed = digest != null
    val tcIcon = when (game.timeClass) {
        GameTimeClass.BULLET -> Icons.Rounded.Bolt
        GameTimeClass.BLITZ -> Icons.Rounded.Speed
        GameTimeClass.RAPID -> Icons.Rounded.Timer
        else -> Icons.Rounded.Schedule
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pal.cardSurface)
            .border(0.75.dp, pal.subtleBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Col 1: Time Control
        Column(
            modifier = Modifier.width(if (isWideLayout) 44.dp else 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(tcIcon, contentDescription = game.timeClass.label, tint = pal.textSecondary, modifier = Modifier.size(16.dp))
            if (game.timeControl.isNotBlank()) {
                Text(
                    text = game.timeControl,
                    color = pal.textMuted,
                    fontSize = 9.5.sp,
                    maxLines = 1
                )
            }
        }

        // Col 2: Players + Opening
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFFF4F4F2)))
                Text(
                    text = game.whiteName + (game.whiteRating?.let { " ($it)" } ?: ""),
                    color = if (game.userColor == "white") pal.textPrimary else pal.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (game.userColor == "white") FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1F242D))
                        .border(0.75.dp, Color(0xFF64748B), CircleShape)
                )
                Text(
                    text = game.blackName + (game.blackRating?.let { " ($it)" } ?: ""),
                    color = if (game.userColor == "black") pal.textPrimary else pal.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (game.userColor == "black") FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (game.opening.isNotBlank()) {
                Text(
                    text = game.opening,
                    color = pal.textMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Col 3: Result Badge
        Box(
            modifier = Modifier
                .width(if (isWideLayout) 52.dp else 26.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(resColor.copy(alpha = 0.18f))
                .border(0.75.dp, resColor.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isWideLayout) "$resSign ${game.result}" else resSign,
                color = resColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        // Col 4: Accuracy / Analyze chip
        Box(
            modifier = Modifier
                .width(if (isWideLayout) 62.dp else 54.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (isLocalAnalyzed) pal.primary.copy(alpha = 0.15f) else pal.elevatedSurface
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = accVal?.let { "${"%.1f".format(it)}%" } ?: "Review",
                color = if (isLocalAnalyzed) pal.primary else pal.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        // Col 5: Moves (wide)
        if (isWideLayout) {
            Text(
                text = if (game.fullMoves > 0) "${game.fullMoves}" else "—",
                color = pal.textSecondary,
                fontSize = 11.sp,
                textAlign = TextAlign.End,
                modifier = Modifier.width(42.dp)
            )
        }

        // Col 6: Date
        Text(
            text = dateLabel,
            color = pal.textMuted,
            fontSize = 10.5.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.width(if (isWideLayout) 56.dp else 42.dp)
        )

        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete game",
            tint = pal.textMuted,
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onDelete)
        )
    }
}

@Composable
internal fun SmallActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (enabled) accent.copy(alpha = 0.14f) else pal.elevatedSurface)
            .border(0.75.dp, if (enabled) accent.copy(alpha = 0.4f) else pal.subtleBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (enabled) accent else pal.textMuted, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            color = if (enabled) accent else pal.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
internal fun FilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val pal = LocalMvPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else pal.cardSurface)
            .border(0.8.dp, if (selected) accent.copy(alpha = 0.65f) else pal.subtleBorder, RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accent else pal.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
