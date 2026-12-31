package com.maiavision.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.maiavision.chess.ChessBoard
import com.maiavision.chess.Color
import com.maiavision.chess.LocalTacticalEvaluator
import com.maiavision.chess.MoveGenerator
import com.maiavision.chess.WdlProbs
import com.maiavision.studio.StudioStateCoordinator
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

data class StockfishPositionEval(
    val multiPvResult: LocalTacticalEvaluator.PositionMultiPvResult,
    val whiteWdl: WdlProbs? = null
)

/**
 * Pure-Kotlin UCI output parser for Stockfish 19 Lite (handles MultiPV 1..5, cp/mate,
 * Stockfish UCI_ShowWDL, and STM-to-White perspective normalization).
 */
internal object StockfishUciParser {

    data class ParsedInfoLine(
        val depth: Int,
        val multipv: Int,
        val stmCp: Int?,
        val stmMate: Int?,
        val isBound: Boolean,
        val wdlWin: Int?,
        val wdlDraw: Int?,
        val wdlLoss: Int?,
        val pvMoves: List<String>
    )

    fun parseInfoLine(line: String): ParsedInfoLine? {
        if (!line.startsWith("info ") || !line.contains(" pv ")) return null
        val tokens = line.trim().split(Regex("""\s+"""))
        var depth = 0
        var multipv = 1
        var stmCp: Int? = null
        var stmMate: Int? = null
        var isBound = false
        var wdlW: Int? = null
        var wdlD: Int? = null
        var wdlL: Int? = null
        val pv = ArrayList<String>()

        var i = 1
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> {
                    depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: depth
                    i += 2
                }
                "multipv" -> {
                    multipv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 1
                    i += 2
                }
                "score" -> {
                    val kind = tokens.getOrNull(i + 1)
                    val value = tokens.getOrNull(i + 2)?.toIntOrNull()
                    if (kind == "cp" && value != null) stmCp = value
                    else if (kind == "mate" && value != null) stmMate = value
                    i += 3
                }
                "upperbound", "lowerbound" -> {
                    isBound = true
                    i++
                }
                "wdl" -> {
                    wdlW = tokens.getOrNull(i + 1)?.toIntOrNull()
                    wdlD = tokens.getOrNull(i + 2)?.toIntOrNull()
                    wdlL = tokens.getOrNull(i + 3)?.toIntOrNull()
                    i += 4
                }
                "pv" -> {
                    for (j in (i + 1) until tokens.size) {
                        val m = tokens[j]
                        if (m.length in 4..5) pv.add(m)
                    }
                    break
                }
                else -> i++
            }
        }
        if (pv.isEmpty() || (stmCp == null && stmMate == null)) return null
        return ParsedInfoLine(
            depth = depth,
            multipv = multipv.coerceIn(1, 5),
            stmCp = stmCp,
            stmMate = stmMate,
            isBound = isBound,
            wdlWin = wdlW,
            wdlDraw = wdlD,
            wdlLoss = wdlL,
            pvMoves = pv
        )
    }

    fun buildPositionEval(
        board: ChessBoard,
        legalMoveCount: Int,
        infoLines: List<String>,
        bestMoveLine: String? = null
    ): StockfishPositionEval {
        val fen = board.toFen()
        val whiteToMove = board.sideToMove == Color.WHITE
        val sign = if (whiteToMove) 1 else -1

        val bestByPv = LinkedHashMap<Int, ParsedInfoLine>()
        for (raw in infoLines) {
            val parsed = parseInfoLine(raw) ?: continue
            val existing = bestByPv[parsed.multipv]
            val replace = when {
                existing == null -> true
                parsed.depth > existing.depth -> true
                parsed.depth == existing.depth && existing.isBound && !parsed.isBound -> true
                parsed.depth == existing.depth && !parsed.isBound -> true
                else -> false
            }
            if (replace) bestByPv[parsed.multipv] = parsed
        }

        val sortedPvs = bestByPv.entries
            .sortedBy { it.key }
            .map { (_, info) ->
                val whiteMate = info.stmMate?.let { m ->
                    if (m == 0) {
                        if (whiteToMove) -1 else 1
                    } else {
                        m * sign
                    }
                }
                val whiteCp = when {
                    whiteMate != null -> if (whiteMate > 0) 20_000 - kotlin.math.abs(whiteMate) else -20_000 + kotlin.math.abs(whiteMate)
                    info.stmCp != null -> info.stmCp * sign
                    else -> 0
                }
                LocalTacticalEvaluator.MultiPvLine(
                    multipv = info.multipv,
                    depth = info.depth,
                    whiteCp = whiteCp,
                    whiteMate = whiteMate,
                    pvUci = info.pvMoves
                )
            }
            .toMutableList()

        // Ensure bestmove fallback if terminal or minimal search
        if (sortedPvs.isEmpty() && !bestMoveLine.isNullOrBlank()) {
            val bm = bestMoveLine.removePrefix("bestmove ").trim().split(' ').firstOrNull()
            if (!bm.isNullOrBlank() && bm != "(none)") {
                sortedPvs.add(
                    LocalTacticalEvaluator.MultiPvLine(
                        multipv = 1,
                        depth = 1,
                        whiteCp = 0,
                        whiteMate = null,
                        pvUci = listOf(bm)
                    )
                )
            }
        }

        val primaryInfo = bestByPv[1]
        val whiteWdl = if (primaryInfo?.wdlWin != null && primaryInfo.wdlDraw != null && primaryInfo.wdlLoss != null) {
            val wMille = if (whiteToMove) primaryInfo.wdlWin else primaryInfo.wdlLoss
            val lMille = if (whiteToMove) primaryInfo.wdlLoss else primaryInfo.wdlWin
            val dMille = primaryInfo.wdlDraw
            val sum = (wMille + dMille + lMille).coerceAtLeast(1)
            val wPct = ((wMille * 100.0) / sum).roundToInt().coerceIn(0, 100)
            val dPct = ((dMille * 100.0) / sum).roundToInt().coerceIn(0, 100 - wPct)
            val bPct = (100 - wPct - dPct).coerceAtLeast(0)
            WdlProbs(whitePct = wPct, drawPct = dPct, blackPct = bPct)
        } else null

        return StockfishPositionEval(
            multiPvResult = LocalTacticalEvaluator.PositionMultiPvResult(
                fen = fen,
                depth = sortedPvs.firstOrNull()?.depth ?: 0,
                legalMoveCount = legalMoveCount,
                lines = sortedPvs
            ),
            whiteWdl = whiteWdl
        )
    }
}

/**
 * Isolated headless WebView host running official Stockfish 19 Lite NNUE WASM in a background
 * Web Worker strictly for post-game Review and Analysis (never active during live bot/play).
 */
class StockfishReviewEngine(private val context: Context) : AutoCloseable {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val evalMutex = Mutex()
    private val initMutex = Mutex()

    @Volatile private var webView: WebView? = null
    @Volatile private var nativeProcess: Process? = null
    @Volatile private var nativeWriter: BufferedWriter? = null
    @Volatile private var nativeReaderThread: Thread? = null
    @Volatile private var usingNativeBackend: Boolean = false
    private val nativeWriteLock = Any()
    private val nativeThreadCount: Int = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

    @Volatile private var isDisposed = false
    @Volatile private var readyDeferred: CompletableDeferred<Boolean>? = null
    @Volatile private var fenceDeferred: CompletableDeferred<Boolean>? = null
    @Volatile private var searchDeferred: CompletableDeferred<List<String>>? = null
    @Volatile private var activeSearchSeq: Long = 0L

    private val searchLinesBuffer = ArrayList<String>(64)
    private val bufferLock = Any()

    @Volatile var isEngineReady: Boolean = false
        private set

    @Volatile var activeBackendLabel: String = "Stockfish 19 WASM"
        private set

    suspend fun ensureReady(): Boolean = initMutex.withLock {
        if (isDisposed) return false
        if (isEngineReady && ((usingNativeBackend && nativeProcess != null) || webView != null)) return true

        // 1) Prefer Native ARM64 C++ Stockfish binary (libstockfish_native.so in nativeLibraryDir)
        if (tryStartNativeBackend()) {
            usingNativeBackend = true
            isEngineReady = true
            activeBackendLabel = "Stockfish 17 Native ARM64 (${nativeThreadCount}T)"
            StudioStateCoordinator.reportStockfishBackend(
                label = activeBackendLabel,
                isNative = true,
                threads = nativeThreadCount
            )
            Log.i(TAG, "Initialized $activeBackendLabel")
            return true
        }

        // 2) Safe fallback to isolated WebView Stockfish 19 Lite WASM worker
        usingNativeBackend = false
        val deferred = CompletableDeferred<Boolean>()
        readyDeferred = deferred

        mainHandler.post {
            if (isDisposed) {
                deferred.complete(false)
                return@post
            }
            try {
                createWorkerWebView()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to initialize Stockfish 19 Lite WebView: ${e.message}")
                deferred.complete(false)
            }
        }

        val ok = withTimeoutOrNull(14_000L) { deferred.await() } ?: false
        isEngineReady = ok
        if (ok) {
            activeBackendLabel = "Stockfish 19 WASM"
            StudioStateCoordinator.reportStockfishBackend(
                label = activeBackendLabel,
                isNative = false,
                threads = 1
            )
        } else {
            mainHandler.post { destroyWebViewOnMain() }
        }
        ok
    }

    private suspend fun tryStartNativeBackend(): Boolean {
        val nativeDir = context.applicationInfo.nativeLibraryDir ?: return false
        val binFile = File(nativeDir, NATIVE_BINARY_NAME)
        if (!binFile.exists() || !binFile.canExecute()) {
            return false
        }
        destroyNativeProcess()
        val deferred = CompletableDeferred<Boolean>()
        readyDeferred = deferred
        return try {
            val proc = ProcessBuilder(binFile.absolutePath)
                .redirectErrorStream(true)
                .start()
            val writer = BufferedWriter(OutputStreamWriter(proc.outputStream, Charsets.UTF_8))
            nativeProcess = proc
            nativeWriter = writer
            usingNativeBackend = true

            val reader = Thread({
                try {
                    BufferedReader(InputStreamReader(proc.inputStream, Charsets.UTF_8)).use { br ->
                        while (!isDisposed) {
                            val line = br.readLine() ?: break
                            handleUciLine(line)
                        }
                    }
                } catch (_: Exception) {
                    // Process terminated cleanly or disposed
                }
            }, "MaiaSfNativeReader").apply {
                isDaemon = true
                start()
            }
            nativeReaderThread = reader

            sendCommandRaw("uci")
            val ok = withTimeoutOrNull(10_000L) { deferred.await() } ?: false
            if (!ok) {
                destroyNativeProcess()
                usingNativeBackend = false
            }
            ok
        } catch (e: Exception) {
            Log.w(TAG, "Native Stockfish start failed, falling back to WASM: ${e.message}")
            destroyNativeProcess()
            usingNativeBackend = false
            false
        }
    }

    private fun handleUciLine(rawLine: String?) {
        val clean = rawLine?.trim() ?: return
        if (clean.startsWith("error ")) {
            Log.w(TAG, "Stockfish worker error: $clean")
            readyDeferred?.complete(false)
            fenceDeferred?.complete(false)
            return
        }
        if (clean == "uciok") {
            if (usingNativeBackend) {
                sendCommandRaw("setoption name Threads value $nativeThreadCount")
                sendCommandRaw("setoption name Hash value 64")
            } else {
                sendCommandRaw("setoption name Hash value 32")
            }
            sendCommandRaw("setoption name UCI_ShowWDL value true")
            sendCommandRaw("isready")
            return
        }
        if (clean == "readyok") {
            readyDeferred?.complete(true)
            fenceDeferred?.complete(true)
            return
        }
        val curSearch = searchDeferred
        if (curSearch != null && fenceDeferred == null) {
            if (clean.startsWith("info ")) {
                synchronized(bufferLock) {
                    searchLinesBuffer.add(clean)
                }
            } else if (clean.startsWith("bestmove")) {
                val snapshot = synchronized(bufferLock) {
                    searchLinesBuffer.add(clean)
                    searchLinesBuffer.toList().also { searchLinesBuffer.clear() }
                }
                curSearch.complete(snapshot)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    private fun createWorkerWebView() {
        destroyWebViewOnMain()
        val wv = WebView(context.applicationContext).apply {
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
            }
            addJavascriptInterface(object {
                @JavascriptInterface
                fun onUciLine(line: String?) {
                    handleUciLine(line)
                }
            }, "SfBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val url = request?.url ?: return null
                    if (url.host != "stockfish.local") return null
                    val rawPath = url.path?.trimStart('/') ?: return null
                    val fileName = rawPath.substringAfterLast('/')
                    if (fileName !in ALLOWED_ASSETS) return null
                    val mime = when {
                        fileName.endsWith(".wasm") -> "application/wasm"
                        fileName.endsWith(".js") -> "application/javascript"
                        fileName.endsWith(".html") -> "text/html"
                        else -> "application/octet-stream"
                    }
                    return try {
                        val stream = context.applicationContext.assets.open("stockfish/$fileName")
                        WebResourceResponse(
                            mime,
                            if (mime == "application/wasm") null else "UTF-8",
                            200,
                            "OK",
                            mapOf("Access-Control-Allow-Origin" to "*"),
                            stream
                        )
                    } catch (e: Exception) {
                        Log.w(TAG, "Missing Stockfish asset $fileName: ${e.message}")
                        null
                    }
                }
            }
        }
        webView = wv
        wv.loadUrl("https://stockfish.local/sf_worker.html")
    }

    private fun sendCommandRaw(cmd: String) {
        if (usingNativeBackend) {
            synchronized(nativeWriteLock) {
                runCatching {
                    nativeWriter?.apply {
                        write(cmd)
                        newLine()
                        flush()
                    }
                }
            }
            return
        }
        val escaped = cmd.replace("\\", "\\\\").replace("'", "\\'")
        mainHandler.post {
            webView?.evaluateJavascript("window.__sfSend && window.__sfSend('$escaped');", null)
        }
    }

    suspend fun evaluateSingleBoard(
        board: ChessBoard,
        depth: Int,
        moveTimeMs: Int,
        multiPv: Int = 3
    ): StockfishPositionEval? {
        val legal = MoveGenerator.generateLegalMoves(board)
        val fen = board.toFen()
        if (legal.isEmpty()) {
            val mateWhite = if (board.isInCheck(board.sideToMove)) {
                if (board.sideToMove == Color.WHITE) -1 else 1
            } else null
            val cpWhite = if (mateWhite != null) {
                if (mateWhite > 0) 20_000 else -20_000
            } else 0
            return StockfishPositionEval(
                multiPvResult = LocalTacticalEvaluator.PositionMultiPvResult(
                    fen = fen,
                    depth = 1,
                    legalMoveCount = 0,
                    lines = listOf(
                        LocalTacticalEvaluator.MultiPvLine(
                            multipv = 1,
                            depth = 1,
                            whiteCp = cpWhite,
                            whiteMate = mateWhite,
                            pvUci = emptyList()
                        )
                    )
                ),
                whiteWdl = when {
                    mateWhite == null -> WdlProbs(0, 100, 0)
                    mateWhite > 0 -> WdlProbs(100, 0, 0)
                    else -> WdlProbs(0, 0, 100)
                }
            )
        }

        if (!ensureReady()) return null
        return evalMutex.withLock {
            currentCoroutineContext().ensureActive()
            val pv = multiPv.coerceIn(1, minOf(3, legal.size))
            val d = depth.coerceIn(6, 20)
            val ms = moveTimeMs.coerceIn(300, 20_000)

            // Fence any in-flight search (stop -> isready/readyok) so delayed bestmove cannot cross-contaminate
            activeSearchSeq++
            searchDeferred = null
            val fDef = CompletableDeferred<Boolean>()
            fenceDeferred = fDef
            sendCommandRaw("stop")
            sendCommandRaw("isready")
            val synced = withTimeoutOrNull(1_200L) { fDef.await() } ?: false
            fenceDeferred = null
            if (!synced || isDisposed) return@withLock null

            synchronized(bufferLock) { searchLinesBuffer.clear() }
            val resultDef = CompletableDeferred<List<String>>()
            searchDeferred = resultDef

            sendCommandRaw("setoption name MultiPV value $pv")
            sendCommandRaw("position fen $fen")
            if (ms >= 4_000) sendCommandRaw("go depth $d") else sendCommandRaw("go depth $d movetime $ms")

            val lines = withTimeoutOrNull((ms + 2_500L)) { resultDef.await() }
            searchDeferred = null
            if (lines == null) {
                sendCommandRaw("stop")
                return@withLock null
            }
            val infoLines = lines.filter { it.startsWith("info ") }
            val bestLine = lines.lastOrNull { it.startsWith("bestmove") }
            StockfishUciParser.buildPositionEval(
                board = board,
                legalMoveCount = legal.size,
                infoLines = infoLines,
                bestMoveLine = bestLine
            )
        }
    }

    suspend fun evaluateGameBoards(
        boards: List<ChessBoard>,
        depth: Int,
        moveTimeMs: Int,
        multiPv: Int = 2,
        onProgress: ((Int, Int) -> Unit)? = null
    ): List<StockfishPositionEval?>? {
        if (boards.isEmpty() || !ensureReady()) return null
        sendCommandRaw("ucinewgame")
        val firstSeenByKey = LinkedHashMap<String, StockfishPositionEval>(boards.size)
        val out = ArrayList<StockfishPositionEval?>(boards.size)
        for (idx in boards.indices) {
            currentCoroutineContext().ensureActive()
            val fKey = com.maiavision.chess.MatchReviewMath.fenKey4(boards[idx])
            val cached = firstSeenByKey[fKey]
            val ev = if (cached != null) {
                cached
            } else {
                var fresh = evaluateSingleBoard(
                    board = boards[idx],
                    depth = depth,
                    moveTimeMs = moveTimeMs,
                    multiPv = multiPv
                )
                if (fresh == null) {
                    fresh = evaluateSingleBoard(
                        board = boards[idx],
                        depth = (depth - 2).coerceAtLeast(6),
                        moveTimeMs = moveTimeMs + 400,
                        multiPv = multiPv
                    )
                }
                fresh?.also { firstSeenByKey[fKey] = it }
            }
            out.add(ev)
            onProgress?.invoke(idx + 1, boards.size)
        }
        return out
    }

    /**
     * Selective +4 depth second pass on doubtful sacrifices & near-ties (Eloholic movesToRecheck).
     */
    suspend fun recheckGameBoards(
        boards: List<ChessBoard>,
        indices: List<Int>,
        depth: Int,
        moveTimeMs: Int,
        multiPv: Int = 2,
        onProgress: ((Int, Int) -> Unit)? = null
    ): Map<Int, StockfishPositionEval?> {
        if (indices.isEmpty() || !ensureReady()) return emptyMap()
        val uniqueIndices = indices.filter { it in boards.indices }.distinct()
        val out = LinkedHashMap<Int, StockfishPositionEval?>(uniqueIndices.size)
        for (k in uniqueIndices.indices) {
            currentCoroutineContext().ensureActive()
            val boardIdx = uniqueIndices[k]
            out[boardIdx] = evaluateSingleBoard(
                board = boards[boardIdx],
                depth = depth,
                moveTimeMs = moveTimeMs,
                multiPv = multiPv
            )
            onProgress?.invoke(k + 1, uniqueIndices.size)
        }
        return out
    }

    private fun destroyWebViewOnMain() {
        val current = webView
        webView = null
        if (current != null) {
            runCatching {
                current.stopLoading()
                current.destroy()
            }
        }
    }

    private fun destroyNativeProcess() {
        synchronized(nativeWriteLock) {
            runCatching { nativeWriter?.close() }
            nativeWriter = null
        }
        val proc = nativeProcess
        nativeProcess = null
        if (proc != null) {
            runCatching { proc.destroy() }
        }
        nativeReaderThread = null
    }

    override fun close() {
        isDisposed = true
        isEngineReady = false
        readyDeferred?.cancel()
        searchDeferred?.cancel()
        sendCommandRaw("quit")
        destroyNativeProcess()
        mainHandler.post { destroyWebViewOnMain() }
    }

    companion object {
        private const val TAG = "StockfishReviewEngine"
        private const val NATIVE_BINARY_NAME = "libstockfish_native.so"
        private val ALLOWED_ASSETS = setOf(
            "sf_worker.html",
            "stockfish-19-lite-single.js",
            "stockfish-19-lite-single.wasm"
        )
    }
}
