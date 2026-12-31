package com.maiavision

import android.net.Uri
import org.json.JSONObject

/**
 * Isolated Chess.com / Lichess / Lumichess WebView DOM extraction, URL allow-listing,
 * ad-block rules, and native/API move-dispatch JS builders.
 * Kept separate from WebChessActivity for clean maintenance and fast DOM selector updates.
 */
internal object ChessSiteDomBridge {
    private val TRUSTED_CHESS_DOMAINS = listOf("chess.com", "lichess.org", "lumichess.com")
    private val TRUSTED_OAUTH_DOMAINS = listOf(
        "accounts.google.com",
        "accounts.youtube.com",
        "appleid.apple.com",
        "login.live.com",
        "github.com",
        "www.facebook.com",
        "m.facebook.com"
    )

    const val URL_CHESS_COM = "https://www.chess.com/play"
    const val URL_LICHESS = "https://lichess.org"
    const val URL_LUMICHESS = "https://lumichess.com"

    fun isAllowedChessUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(url)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            TRUSTED_CHESS_DOMAINS.any { domain -> host == domain || host.endsWith(".$domain") }
        } catch (_: Exception) {
            false
        }
    }

    fun isOAuthFlowUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(url)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
            TRUSTED_OAUTH_DOMAINS.any { domain -> host == domain || host.endsWith(".$domain") }
        } catch (_: Exception) {
            false
        }
    }

    fun sanitizeChessUrl(url: String?): String =
        if (isAllowedChessUrl(url)) url!! else URL_CHESS_COM

    fun isAdUrl(host: String, fullUrl: String): Boolean {
        val blockedHosts = listOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "pagead2.googlesyndication.com", "adnxs.com", "amazon-adsystem.com",
            "criteo.com", "pubmatic.com", "rubiconproject.com", "taboola.com",
            "outbrain.com", "moatads.com", "scorecardresearch.com", "openx.net",
            "casalemedia.com", "quantserve.com", "ads.chess.com", "adservice.google"
        )
        if (blockedHosts.any { host == it || host.endsWith(".$it") }) return true
        return fullUrl.contains("/pagead/") || fullUrl.contains("prebid") || fullUrl.contains("/adserver/")
    }

    fun buildCleanCssJs(adBlockEnabled: Boolean, zenMode: Boolean): String {
        val hideAdsCss = if (adBlockEnabled) {
            "#board-layout-ad, .board-layout-ad, .sidebar-ad, .ad-banner, " +
                "[class*=\"ad-wrapper\"], [class*=\"ad-slot\"], [class*=\"ad-container\"], " +
                "[data-cy=\"remove-ads\"], a[href*=\"membership/upgrade\"], .upgrade-banner-component, " +
                "iframe[src*=\"doubleclick\"], iframe[src*=\"googlesyndication\"], iframe[id*=\"google_ads\"] " +
                "{ display: none !important; visibility: hidden !important; height: 0 !important; }"
        } else ""
        val zenCss = if (zenMode) {
            " #sb, .nav-menu-area, .base-sidebar, .sidebar-component, " +
                "header#top .site-title-nav, .nav-panel-component " +
                "{ display: none !important; width: 0 !important; }"
        } else ""
        val css = (hideAdsCss + zenCss).replace("'", "\\'")
        return "(function(){var el=document.getElementById('maia-clean-style');" +
            "if(!el){el=document.createElement('style');el.id='maia-clean-style';document.head.appendChild(el);}" +
            "el.textContent='" + css + "';})();"
    }

    fun buildJumpToPlyJs(plyIndex: Int): String {
        val ply1 = plyIndex + 1
        return "(function(){ var el = document.querySelector('[data-ply=\"$ply1\"]'); if (el) { el.click(); return 'ok'; } " +
            "var moves = document.querySelectorAll('l4x kwdb, .tview2 move, rm6 u8t, wc-simple-move-list .node, .move-list .node'); " +
            "if (moves && moves[$plyIndex]) { moves[$plyIndex].click(); return 'ok'; } return 'none'; })();"
    }

    fun buildExtractGameForReviewJs(): String = """
        (function(){
          try {
            var pgn = '';
            var sanMoves = [];
            var whiteName = '';
            var blackName = '';
            var boards = document.querySelectorAll('wc-chess-board, chess-board, [data-cy="board"]');
            for (var i = 0; i < boards.length; i++) {
              var g = boards[i] && boards[i].game;
              if (g && typeof g.getPGN === 'function') {
                var raw = g.getPGN();
                if (raw && String(raw).trim().length > 2) { pgn = String(raw); break; }
              }
            }
            if (!pgn) {
              var nodes = document.querySelectorAll('wc-simple-move-list .node, .move-list .node, .vertical-move-list .node, [data-ply].node');
              if (nodes && nodes.length > 0) {
                nodes.forEach(function(n) {
                  var fig = n.querySelector('[data-figurine]');
                  var figCh = fig ? (fig.getAttribute('data-figurine') || '') : '';
                  var txt = (n.textContent || '').replace(/\s+/g, '').trim();
                  if (figCh && txt && txt.indexOf(figCh) !== 0 && !/^[NBRQK]/.test(txt) && txt.indexOf('O-') !== 0) {
                    txt = figCh + txt;
                  }
                  if (txt) sanMoves.push(txt);
                });
              }
            }
            if (!pgn && sanMoves.length === 0) {
              var lichessNodes = document.querySelectorAll('l4x kwdb, .tview2 move, .analyse__moves move, rm6 u8t');
              if (lichessNodes && lichessNodes.length > 0) {
                lichessNodes.forEach(function(n) {
                  var t = (n.textContent || '').replace(/\s+/g, '').trim();
                  if (t && !/^\d+\.+$/.test(t)) sanMoves.push(t);
                });
              }
            }
            function pickText(sels) {
              for (var s = 0; s < sels.length; s++) {
                var el = document.querySelector(sels[s]);
                if (el) {
                  var clone = el.cloneNode(true);
                  var strip = clone.querySelectorAll('rating, .user-tagline-rating, .rating, .country-flags-component, .flair-component, .badge');
                  for (var k = 0; k < strip.length; k++) strip[k].remove();
                  var t = String(clone.textContent || '').replace(/\s+/g, ' ').trim();
                  if (t && !/^\d+$/.test(t) && t.length <= 32) return t;
                }
              }
              return '';
            }
            var cgWrap = document.querySelector('.cg-wrap');
            var ccBoard = document.querySelector('wc-chess-board, chess-board, .board');
            var flipped = !!(cgWrap ? cgWrap.classList.contains('orientation-black') : (ccBoard && (ccBoard.classList.contains('flipped') || ccBoard.hasAttribute('flipped'))));
            var topName = pickText(['#board-layout-player-top [data-test-element="user-tagline-username"]', '.player-top [data-test-element="user-tagline-username"]', '.player-top .user-username-component', '#board-layout-player-top .user-username-component', '.ruser-top .user-link', '.ruser-top a', '.player-top .user-link']);
            var botName = pickText(['#board-layout-player-bottom [data-test-element="user-tagline-username"]', '.player-bottom [data-test-element="user-tagline-username"]', '.player-bottom .user-username-component', '#board-layout-player-bottom .user-username-component', '.ruser-bottom .user-link', '.ruser-bottom a', '.player-bottom .user-link']);
            whiteName = flipped ? topName : botName;
            blackName = flipped ? botName : topName;
            return JSON.stringify({ pgn: pgn, sanMoves: sanMoves, whiteName: whiteName, blackName: blackName });
          } catch (e) {
            return JSON.stringify({ pgn: '', sanMoves: [], whiteName: '', blackName: '' });
          }
        })();
    """.trimIndent()

    fun buildChessComMoveJs(fromAlg: String, toAlg: String, promotionChar: String, animate: Boolean): String = """
        (function(){
          try {
            var from = '$fromAlg', to = '$toAlg', promo = '$promotionChar';
            var boards = document.querySelectorAll('wc-chess-board, chess-board, [data-cy="board"]');
            for (var i = 0; i < boards.length; i++) {
              var g = boards[i] && boards[i].game;
              if (!g || typeof g.move !== 'function' || typeof g.getLegalMoves !== 'function') continue;
              var legal = g.getLegalMoves() || [];
              var found = null;
              for (var j = 0; j < legal.length; j++) {
                var m = legal[j];
                if (m.from !== from || m.to !== to) continue;
                var mp = String(m.promotion || '').toLowerCase();
                mp = ({queen:'q', rook:'r', bishop:'b', knight:'n'})[mp] || mp;
                if (!promo || !mp || mp === promo) { found = m; break; }
              }
              if (!found) return 'fallback';
              var payload = Object.assign({}, found, { animate: $animate, userGenerated: true });
              if (found.promotion || promo) payload.promotion = promo || 'q';
              g.move(payload);
              return 'api-ok';
            }
            return 'fallback';
          } catch (e) { return 'fallback'; }
        })();
    """.trimIndent()

    fun buildCancelPremoveJs(): String = """
        (function(){
          try {
            var b = document.querySelector('wc-chess-board, chess-board');
            var g = b && b.game;
            if (g && typeof g.cancelPremove === 'function') { g.cancelPremove(); return 'method'; }
            if (g && typeof g.clearPremove === 'function') { g.clearPremove(); return 'method'; }
          } catch (e) {}
          var btn = document.querySelector('[data-cy="cancel-premove"], .cancel-premove, .premove-cancel');
          if (btn) { btn.click(); return 'button'; }
          try {
            var cg = document.querySelector('cg-board');
            var hasPre = cg && cg.querySelector('square.current-premove, square.premove-dest');
            if (cg && hasPre) {
              var r = cg.getBoundingClientRect();
              if (r.width > 40 && r.height > 40) {
                var cx = r.left + r.width * 0.06;
                var cy = r.top + r.height * 0.06;
                ['mousedown', 'mouseup', 'click'].forEach(function(evType) {
                  cg.dispatchEvent(new MouseEvent(evType, {
                    bubbles: true, cancelable: true, view: window, button: 0, buttons: evType === 'mousedown' ? 1 : 0, clientX: cx, clientY: cy
                  }));
                });
                return 'lichess-click';
              }
            }
          } catch (e) {}
          return 'none';
        })()
    """.trimIndent()

    fun buildAutoNextMatchJs(preferRematch: Boolean): String {
        val prefFlag = if (preferRematch) "true" else "false"
        return """
            (function(){
              try {
                function isVis(el) {
                  if (!el) return false;
                  var st = window.getComputedStyle ? window.getComputedStyle(el) : null;
                  if (st && (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') < 0.1)) return false;
                  var r = el.getBoundingClientRect();
                  return r && r.width > 12 && r.height > 10;
                }
                function isClickable(el) {
                  if (!el || !isVis(el) || el.disabled) return false;
                  if (el.getAttribute && el.getAttribute('aria-disabled') === 'true') return false;
                  var txt = String(el.textContent || el.getAttribute('aria-label') || '').toLowerCase();
                  if (/(abort|resign|draw|decline|cancel|analysis|review|report|share|download|chat)/.test(txt)) return false;
                  return true;
                }
                var rematchSels = [
                  '[data-cy="game-over-modal-rematch-button"]',
                  '.game-over-modal-component [data-cy*="rematch"]',
                  'button.rematch',
                  'a.rematch',
                  '.follow-up .rematch',
                  '.rcontrols .rematch',
                  'button[class*="rematch"]'
                ];
                var newGameSels = [
                  '[data-cy="game-over-modal-new-game-button"]',
                  '.game-over-modal-component [data-cy*="new-game"]',
                  '[data-cy="new-game-index-play"]',
                  '.follow-up a[href*="/lobby"]',
                  '.follow-up a.button',
                  '.game-over-modal-component button.cc-button-primary',
                  'button[aria-label*="New"]'
                ];
                function findBySels(sels) {
                  for (var i = 0; i < sels.length; i++) {
                    var list = document.querySelectorAll(sels[i]);
                    for (var j = 0; j < list.length; j++) {
                      if (isClickable(list[j])) return list[j];
                    }
                  }
                  return null;
                }
                function findByText(re) {
                  var btns = document.querySelectorAll('button, a[role="button"], .follow-up a, .game-over-modal-component a, .game-over-dialog button');
                  for (var i = 0; i < btns.length; i++) {
                    var el = btns[i];
                    if (!isClickable(el)) continue;
                    var txt = String(el.textContent || el.getAttribute('aria-label') || '').replace(/\s+/g, ' ').trim();
                    if (re.test(txt)) return el;
                  }
                  return null;
                }
                var preferRematch = $prefFlag;
                var target = null;
                if (preferRematch) {
                  target = findBySels(rematchSels) || findByText(/^(rematch|play again|again)$/i) || findByText(/\b(rematch|play again)\b/i);
                }
                if (!target) {
                  target = findBySels(newGameSels) || findByText(/^(new game|new match|new \d|play another|new opponent|play)$/i) || findByText(/\b(new game|new match|new opponent|play again)\b/i);
                }
                if (!target && !preferRematch) {
                  target = findBySels(rematchSels) || findByText(/\b(rematch)\b/i);
                }
                if (target) {
                  var lbl = String(target.textContent || target.getAttribute('aria-label') || 'Next').replace(/\s+/g, ' ').trim().slice(0, 32);
                  target.click();
                  return JSON.stringify({ clicked: true, label: lbl });
                }
                return JSON.stringify({ clicked: false, label: '' });
              } catch (e) {
                return JSON.stringify({ clicked: false, label: '' });
              }
            })();
        """.trimIndent()
    }

    fun parseBridgePayload(jsonStr: String): BoardBridgePayload? = try {
        val obj = JSONObject(jsonStr)
        val clockSec = obj.optInt("clockSec", 0)
        val rawClockMs = obj.optDouble("clockMs", -1.0)
        BoardBridgePayload(
            fen = obj.optString("fen", ""),
            flipped = obj.optBoolean("flipped", false),
            site = obj.optString("site", "Web"),
            turnSrc = obj.optString("turnSrc", ""),
            playerWhite = obj.optBoolean("playerWhite", true),
            ownClockMs = when {
                rawClockMs > 0.0 -> rawClockMs.toLong()
                clockSec > 0 -> clockSec * 1000L
                else -> -1L
            },
            oppClockMs = obj.optDouble("oppClockMs", -1.0).toLong(),
            oppRating = obj.optInt("oppRating", 0).takeIf { it in 400..3500 },
            vw = obj.optDouble("vw", 0.0),
            vh = obj.optDouble("vh", 0.0),
            left = obj.optDouble("left", 0.0),
            top = obj.optDouble("top", 0.0),
            right = obj.optDouble("right", 0.0),
            bottom = obj.optDouble("bottom", 0.0),
            ownClockLeft = obj.optDouble("ownClockLeft", 0.0),
            ownClockTop = obj.optDouble("ownClockTop", 0.0),
            ownClockRight = obj.optDouble("ownClockRight", 0.0),
            ownClockBottom = obj.optDouble("ownClockBottom", 0.0),
            oppClockLeft = obj.optDouble("oppClockLeft", 0.0),
            oppClockTop = obj.optDouble("oppClockTop", 0.0),
            oppClockRight = obj.optDouble("oppClockRight", 0.0),
            oppClockBottom = obj.optDouble("oppClockBottom", 0.0),
            gameOver = obj.optBoolean("gameOver", false),
            gameResultText = obj.optString("gameResultText", ""),
            whitePlayerName = obj.optString("whitePlayerName", "").trim().takeIf { it.isNotEmpty() },
            blackPlayerName = obj.optString("blackPlayerName", "").trim().takeIf { it.isNotEmpty() }
        )
    } catch (_: Exception) {
        null
    }

    val DOM_EXTRACTOR_JS: String = """
        (function() {
          if (window.__maiaDirectFenActive) {
            if (window.__maiaForceTick) window.__maiaForceTick();
            return;
          }
          window.__maiaDirectFenActive = true;
          window.__maiaPrevGrid = null;
          window.__maiaLastSide = 'w';
          window.__maiaLastSrc = 'Init';

          function pieceChar(color, type) {
            var m = { p:'p', n:'n', b:'b', r:'r', q:'q', k:'k', pawn:'p', knight:'n', bishop:'b', rook:'r', queen:'q', king:'k' };
            var ch = m[type] || '';
            return (color === 'w' || color === 'white') ? ch.toUpperCase() : ch;
          }

          function flattenGrid(grid) {
            var out = '';
            for (var r = 7; r >= 0; r--) {
              for (var f = 0; f < 8; f++) {
                out += grid[r][f] || '.';
              }
            }
            return out;
          }

          function parseClockMsFromText(txt) {
            if (!txt) return -1;
            var clean = String(txt).trim().replace(/,/g, '.');
            var hm = clean.match(/(\d{1,2}):(\d{2}):(\d{2})/);
            if (hm) {
              return (parseInt(hm[1], 10) * 3600 + parseInt(hm[2], 10) * 60 + parseInt(hm[3], 10)) * 1000;
            }
            var m = clean.match(/(\d{1,3}):(\d{2})(?:\.(\d{1,2}))?/);
            if (m) {
              var frac = m[3] ? (m[3].length === 1 ? parseInt(m[3], 10) * 100 : parseInt(m[3].substring(0, 2), 10) * 10) : 0;
              return parseInt(m[1], 10) * 60000 + parseInt(m[2], 10) * 1000 + frac;
            }
            var d = clean.match(/(?:^|\s)(\d{1,2})\.(\d)(?:\s|$)/);
            if (d) return parseInt(d[1], 10) * 1000 + parseInt(d[2], 10) * 100;
            return -1;
          }

          function collectClocksMs(selectors, boardRect) {
            var found = [];
            var usedEls = [];
            for (var s = 0; s < selectors.length; s++) {
              var els = document.querySelectorAll(selectors[s]);
              for (var i = 0; i < els.length; i++) {
                var el = els[i];
                if (usedEls.indexOf(el) >= 0) continue;
                usedEls.push(el);
                var r = el.getBoundingClientRect();
                if (r.width <= 0 || r.height <= 0) continue;
                if (boardRect) {
                  var cx = r.left + r.width * 0.5;
                  if (cx < boardRect.left - 30 || cx > boardRect.right + 30) continue;
                }
                var ms = parseClockMsFromText(el.textContent || '');
                if (ms < 0) continue;
                found.push({
                  ms: ms,
                  top: r.top + r.height * 0.5,
                  rect: { left: r.left, top: r.top, right: r.right, bottom: r.bottom }
                });
              }
            }
            found.sort(function(a, b) { return a.top - b.top; });
            return found;
          }

          function resolveOwnAndOppClock(clocks, playerWhite, flipped) {
            var z = { left: 0, top: 0, right: 0, bottom: 0 };
            if (!clocks || clocks.length === 0) return { own: 0, opp: 0, ownRect: z, oppRect: z };
            if (clocks.length === 1) return { own: clocks[0].ms, opp: 0, ownRect: clocks[0].rect || z, oppRect: z };
            var topClk = clocks[0];
            var botClk = clocks[clocks.length - 1];
            var bottomIsMe = !flipped;
            if (typeof playerWhite === 'boolean' && (playerWhite === !flipped || playerWhite !== !flipped)) {
              bottomIsMe = (playerWhite === !flipped);
            }
            return bottomIsMe
              ? { own: botClk.ms, opp: topClk.ms, ownRect: botClk.rect || z, oppRect: topClk.rect || z }
              : { own: topClk.ms, opp: botClk.ms, ownRect: topClk.rect || z, oppRect: botClk.rect || z };
          }

          function parseOpponentRating(selectors) {
            for (var s = 0; s < selectors.length; s++) {
              var el = document.querySelector(selectors[s]);
              if (el) {
                var m = (el.textContent || '').match(/\b([4-9]\d{2}|[1-3]\d{3})\b/);
                if (m) return parseInt(m[1], 10);
              }
            }
            return 0;
          }

          function parsePlayerName(selectors) {
            for (var s = 0; s < selectors.length; s++) {
              var el = document.querySelector(selectors[s]);
              if (el) {
                try {
                  var clone = el.cloneNode(true);
                  var strip = clone.querySelectorAll('rating, .user-tagline-rating, .rating, .country-flags-component, .flair-component, .badge');
                  for (var k = 0; k < strip.length; k++) strip[k].remove();
                  var t = String(clone.textContent || '').replace(/\s+/g, ' ').trim();
                  if (t && !/^\d+$/.test(t) && t.length <= 32) return t;
                } catch (e) {}
              }
            }
            return '';
          }

          function metaFlatFromPlacement(placement) {
            var cells = [];
            for (var i = 0; i < 64; i++) cells.push('.');
            var ranks = String(placement || '').split('/');
            for (var rIdx = 0; rIdx < ranks.length && rIdx < 8; rIdx++) {
              var r = 7 - rIdx, f = 0;
              for (var c = 0; c < ranks[rIdx].length; c++) {
                var ch = ranks[rIdx].charAt(c);
                if (ch >= '1' && ch <= '8') { f += parseInt(ch, 10); }
                else { if (f >= 0 && f < 8) cells[r * 8 + f] = ch; f++; }
              }
            }
            return cells.join('');
          }

          function syncMetaFromApiFen(parts) {
            window.__maiaFenPrevCells = metaFlatFromPlacement(parts[0]);
            window.__maiaFenCastle = parts[2] || '-';
            window.__maiaFenEp = parts[3] || '-';
            window.__maiaFenHalf = parseInt(parts[4] || '0', 10) || 0;
            window.__maiaFenFull = parseInt(parts[5] || '1', 10) || 1;
          }

          function removeCastleChars(rights, fromIdx, toIdx) {
            var out = rights === '-' ? '' : rights;
            function cut(chars) {
              for (var k = 0; k < chars.length; k++) out = out.split(chars.charAt(k)).join('');
            }
            if (fromIdx === 4 || toIdx === 4) cut('KQ');
            if (fromIdx === 0 || toIdx === 0) cut('Q');
            if (fromIdx === 7 || toIdx === 7) cut('K');
            if (fromIdx === 60 || toIdx === 60) cut('kq');
            if (fromIdx === 56 || toIdx === 56) cut('q');
            if (fromIdx === 63 || toIdx === 63) cut('k');
            return out || '-';
          }

          function pickGridTransition(prev, curr, nextSide) {
            var expectedMover = nextSide === 'w' ? 'b' : 'w';
            var froms = [], tos = [];
            for (var i = 0; i < 64; i++) {
              if (prev[i] !== '.' && prev[i] !== curr[i]) froms.push(i);
              if (curr[i] !== '.' && curr[i] !== prev[i]) tos.push(i);
            }
            var best = null, bestScore = -1;
            for (var a = 0; a < froms.length; a++) {
              var fi = froms[a], piece = prev[fi];
              var fr = Math.floor(fi / 8), ff = fi % 8;
              var isWhite = piece === piece.toUpperCase();
              var colorGroup = isWhite ? 'w' : 'b';
              for (var b = 0; b < tos.length; b++) {
                var ti = tos[b], dr = Math.floor(ti / 8) - fr, df = Math.floor(ti % 8) - ff;
                var adf = Math.abs(df), adr = Math.abs(dr);
                var score = (colorGroup === expectedMover) ? 30 : 0;
                var pl = piece.toLowerCase();
                var ok = false;
                if (pl === 'p') {
                  var dir = isWhite ? 1 : -1;
                  if (df === 0 && (dr === dir || dr === 2 * dir)) ok = true;
                  if (adf === 1 && dr === dir) ok = true;
                } else if (pl === 'k') {
                  if ((adf <= 1 && adr <= 1 && (adf + adr) > 0) || (df === 2 || df === -2) && dr === 0) ok = true;
                  if (adr === 0 && adf === 2) score += 50;
                } else if (pl === 'n') {
                  if ((adf === 1 && adr === 2) || (adf === 2 && adr === 1)) ok = true;
                } else if (pl === 'b') {
                  if (adf === adr && adf > 0) ok = true;
                } else if (pl === 'r') {
                  if ((df === 0 && dr !== 0) || (dr === 0 && df !== 0)) ok = true;
                } else if (pl === 'q') {
                  if (adf === adr && adf > 0 || (df === 0 && dr !== 0) || (dr === 0 && df !== 0)) ok = true;
                }
                if (ok && score > bestScore) { bestScore = score; best = { from: fi, to: ti, piece: piece, fr: fr, ff: ff }; }
              }
            }
            return best;
          }

          function buildFen(grid, side) {
            var ranks = [];
            var cells = [];
            for (var r = 7; r >= 0; r--) {
              var s = '', empty = 0;
              for (var f = 0; f < 8; f++) {
                var p = grid[r][f];
                cells.push(p || '.');
                if (!p) { empty++; }
                else { if (empty > 0) { s += empty; empty = 0; } s += p; }
              }
              if (empty > 0) s += empty;
              ranks.push(s);
            }
            var ordered = [];
            for (var rr = 0; rr < 8; rr++) {
              for (var ff = 0; ff < 8; ff++) ordered.push(grid[rr][ff] || '.');
            }
            var curr = ordered.join('');
            var prev = window.__maiaFenPrevCells || null;
            var castle = window.__maiaFenCastle;
            var ep = window.__maiaFenEp || '-';
            var half = window.__maiaFenHalf || 0;
            var full = window.__maiaFenFull || 1;

            if (castle === null || castle === undefined) {
              var wk = (grid[0][4]==='K' && grid[0][7]==='R') ? 'K' : '';
              var wq = (grid[0][4]==='K' && grid[0][0]==='R') ? 'Q' : '';
              var bk = (grid[7][4]==='k' && grid[7][7]==='r') ? 'k' : '';
              var bq = (grid[7][4]==='k' && grid[7][0]==='r') ? 'q' : '';
              castle = (wk+wq+bk+bq) || '-';
            }

            if (prev === null) {
              ep = '-'; half = 0; full = 1;
            } else if (curr !== prev) {
              var tr = pickGridTransition(prev, curr, side);
              if (tr) {
                castle = removeCastleChars(castle, tr.from, tr.to);
                ep = (tr.piece.toLowerCase() === 'p' && Math.abs(Math.floor(tr.to / 8) - tr.fr) === 2)
                  ? (String.fromCharCode(97 + tr.ff) + ((tr.fr + Math.floor(tr.to / 8)) / 2 + 1)) : '-';
                var isCap = prev[tr.to] !== '.' || (tr.piece.toLowerCase() === 'p' && tr.ff !== (tr.to % 8));
                half = (tr.piece.toLowerCase() === 'p' || isCap) ? 0 : (half + 1);
                if (tr.piece === tr.piece.toLowerCase()) full++;
              } else {
                var keep = '';
                if (castle.indexOf('K') >= 0 && curr[4] === 'K' && curr[7] === 'R') keep += 'K';
                if (castle.indexOf('Q') >= 0 && curr[4] === 'K' && curr[0] === 'R') keep += 'Q';
                if (castle.indexOf('k') >= 0 && curr[60] === 'k' && curr[63] === 'r') keep += 'k';
                if (castle.indexOf('q') >= 0 && curr[60] === 'k' && curr[56] === 'r') keep += 'q';
                castle = keep || '-';
                ep = '-'; half = 0;
              }
            }
            window.__maiaFenPrevCells = curr;
            window.__maiaFenCastle = castle;
            window.__maiaFenEp = ep;
            window.__maiaFenHalf = half;
            window.__maiaFenFull = full;
            return ranks.join('/') + ' ' + side + ' ' + castle + ' ' + ep + ' ' + half + ' ' + full;
          }

          function inferTurnFromGridDiff(grid) {
            var flat = flattenGrid(grid);
            if (!window.__maiaPrevGrid) {
              window.__maiaPrevGrid = flat;
              return null;
            }
            if (flat === window.__maiaPrevGrid) return window.__maiaLastSide;
            var prev = window.__maiaPrevGrid;
            var disappearedWhite = 0, disappearedBlack = 0;
            var appearedWhite = 0, appearedBlack = 0;
            var diffs = 0;
            for (var i = 0; i < 64; i++) {
              if (prev[i] !== flat[i]) {
                diffs++;
                if (prev[i] !== '.') {
                  if (prev[i] === prev[i].toUpperCase()) disappearedWhite++; else disappearedBlack++;
                }
                if (flat[i] !== '.') {
                  if (flat[i] === flat[i].toUpperCase()) appearedWhite++; else appearedBlack++;
                }
              }
            }
            window.__maiaPrevGrid = flat;
            if (diffs >= 2 && diffs <= 4) {
              if (appearedWhite > 0 && appearedBlack === 0) return 'b';
              if (appearedBlack > 0 && appearedWhite === 0) return 'w';
              if (disappearedWhite > 0 && disappearedBlack === 0) return 'b';
              if (disappearedBlack > 0 && disappearedWhite === 0) return 'w';
            }
            return window.__maiaLastSide;
          }

          function detectChessComFlipped(board, rect) {
            var sqW = rect.width / 8, sqH = rect.height / 8;
            var root = (board.shadowRoot && board.querySelectorAll('.piece').length === 0) ? board.shadowRoot : board;
            var pieces = root.querySelectorAll('.piece');
            var normalVotes = 0, flippedVotes = 0;
            if (pieces && pieces.length > 0 && sqW > 6 && sqH > 6) {
              for (var i = 0; i < pieces.length; i++) {
                var el = pieces[i];
                var cls = (typeof el.className === 'string') ? el.className : '';
                var sm = cls.match(/\bsquare-(\d)(\d)\b/);
                if (!sm) continue;
                var f = parseInt(sm[1], 10);
                var r = parseInt(sm[2], 10);
                if (f < 1 || f > 8 || r < 1 || r > 8) continue;
                var pr = el.getBoundingClientRect();
                if (pr.width < 4 || pr.height < 4) continue;
                var vCol = Math.round(((pr.left + pr.width * 0.5) - rect.left) / sqW - 0.5);
                var vRow = Math.round(((pr.top + pr.height * 0.5) - rect.top) / sqH - 0.5);
                var distNormal = Math.abs(vRow - (8 - r)) + Math.abs(vCol - (f - 1));
                var distFlipped = Math.abs(vRow - (r - 1)) + Math.abs(vCol - (8 - f));
                if (distFlipped < distNormal) flippedVotes++;
                else if (distNormal < distFlipped) normalVotes++;
              }
            }
            if (flippedVotes !== normalVotes) return flippedVotes > normalVotes;

            try {
              var coords = root.querySelectorAll('svg.coordinates text, .coordinates text, text.coordinate-light, text.coordinate-dark');
              for (var c = 0; c < coords.length; c++) {
                var t = (coords[c].textContent || '').trim();
                if (t === '1' || t === '8') {
                  var tr = coords[c].getBoundingClientRect();
                  if (tr.height > 0) {
                    var isTopHalf = (tr.top + tr.height * 0.5) < (rect.top + rect.height * 0.45);
                    if (t === '1' && isTopHalf) return true;
                    if (t === '8' && isTopHalf) return false;
                  }
                }
              }
            } catch (e) {}

            if (board.classList.contains('flipped') || board.hasAttribute('flipped') || board.flipped === true) return true;
            try {
              if (board.game && typeof board.game.getOptions === 'function') {
                var opts = board.game.getOptions();
                if (opts && typeof opts.flipped === 'boolean') return opts.flipped;
              }
              if (board.game && typeof board.game.getPlayingAs === 'function') {
                var pa0 = board.game.getPlayingAs();
                if (pa0 === 2) return true;
                if (pa0 === 1) return false;
              }
            } catch (e) {}
            return false;
          }

          function detectGameOver(isChessCom) {
            function isElVisible(el) {
              if (!el) return false;
              var r = el.getBoundingClientRect();
              if (!r || r.width < 12 || r.height < 10) return false;
              var st = window.getComputedStyle ? window.getComputedStyle(el) : null;
              return !(st && (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') < 0.1));
            }
            if (isChessCom) {
              var ccSels = [
                '.game-over-modal-component',
                '[data-cy="game-over-modal"]',
                '[data-cy="game-over-modal-new-game-button"]',
                '[data-cy="game-over-modal-rematch-button"]',
                '.game-over-dialog',
                '.game-over-header'
              ];
              for (var i = 0; i < ccSels.length; i++) {
                var el = document.querySelector(ccSels[i]);
                if (isElVisible(el)) {
                  var titleEl = document.querySelector('.game-over-modal-component .header-title-component, .game-over-header, .game-over-modal-title');
                  var txt = titleEl ? String(titleEl.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 48) : 'Game Over';
                  return { over: true, text: txt || 'Game Over' };
                }
              }
              return { over: false, text: '' };
            }
            var liSels = [
              '.follow-up .rematch',
              '.rcontrols .rematch',
              '.result-wrap .result',
              '.game__meta .status'
            ];
            for (var k = 0; k < liSels.length; k++) {
              var lel = document.querySelector(liSels[k]);
              if (!isElVisible(lel)) continue;
              var ltxt = String(lel.textContent || '').replace(/\s+/g, ' ').trim();
              if (liSels[k].indexOf('status') >= 0) {
                if (/(checkmate|resign|time out|stalemate|draw|abandoned|victorious|won|wins|cheat|mate)/i.test(ltxt)) {
                  return { over: true, text: ltxt.slice(0, 48) };
                }
              } else {
                return { over: true, text: (ltxt || 'Game Over').slice(0, 48) };
              }
            }
            return { over: false, text: '' };
          }

          function extractChessCom() {
            var board = document.querySelector('wc-chess-board, chess-board, .board');
            if (!board) return null;
            var rect = board.getBoundingClientRect();
            if (rect.width < 80 || rect.height < 80) return null;
            var flipped = detectChessComFlipped(board, rect);
            var playerWhite = !flipped;
            try {
              if (board.game && typeof board.game.getPlayingAs === 'function') {
                var paPre = board.game.getPlayingAs();
                if (paPre === 1) playerWhite = true;
                else if (paPre === 2) playerWhite = false;
              }
            } catch (e) {}
            var clocksInfo = resolveOwnAndOppClock(collectClocksMs(['.clock-component', '[data-cy="clock-time"]', '.clock-time-monospace'], rect), playerWhite, flipped);
            var clockMs = clocksInfo.own;
            var oppClockMs = clocksInfo.opp;
            var clockSec = clockMs > 0 ? Math.ceil(clockMs / 1000) : 0;
            var oppRating = parseOpponentRating(['.player-top .user-tagline-rating', '#board-layout-player-top .user-tagline-rating', '.user-tagline-rating']);
            var topName = parsePlayerName(['#board-layout-player-top [data-test-element="user-tagline-username"]', '.player-top [data-test-element="user-tagline-username"]', '.player-top .user-username-component', '#board-layout-player-top .user-username-component', '.player-top [class*="username"]']);
            var botName = parsePlayerName(['#board-layout-player-bottom [data-test-element="user-tagline-username"]', '.player-bottom [data-test-element="user-tagline-username"]', '.player-bottom .user-username-component', '#board-layout-player-bottom .user-username-component', '.player-bottom [class*="username"]']);
            var ccWhiteName = flipped ? topName : botName;
            var ccBlackName = flipped ? botName : topName;
            var ccOver = detectGameOver(true);

            try {
              if (board.game && typeof board.game.getFEN === 'function') {
                var apiFen = board.game.getFEN();
                if (apiFen && apiFen.indexOf('/') > 0) {
                  var parts = apiFen.trim().split(/\s+/);
                  if (typeof board.game.getTurn === 'function') {
                    var t = board.game.getTurn();
                    if (t === 1) parts[1] = 'w';
                    else if (t === 2) parts[1] = 'b';
                  }
                  var finalFen = parts.join(' ');
                  syncMetaFromApiFen(parts);
                  window.__maiaLastSide = parts[1] || 'w';
                  window.__maiaLastSrc = 'API';
                  return {
                    site: 'Chess.com', fen: finalFen, flipped: flipped, playerWhite: playerWhite,
                    turnSrc: 'API', clockSec: clockSec, clockMs: clockMs, oppClockMs: oppClockMs, oppRating: oppRating,
                    vw: window.innerWidth || 0, vh: window.innerHeight || 0,
                    left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom,
                    ownClockLeft: clocksInfo.ownRect.left, ownClockTop: clocksInfo.ownRect.top,
                    ownClockRight: clocksInfo.ownRect.right, ownClockBottom: clocksInfo.ownRect.bottom,
                    oppClockLeft: clocksInfo.oppRect.left, oppClockTop: clocksInfo.oppRect.top,
                    oppClockRight: clocksInfo.oppRect.right, oppClockBottom: clocksInfo.oppRect.bottom,
                    gameOver: ccOver.over, gameResultText: ccOver.text,
                    whitePlayerName: ccWhiteName, blackPlayerName: ccBlackName
                  };
                }
              }
            } catch (e) {}

            var pieces = board.querySelectorAll('.piece');
            if ((!pieces || pieces.length < 2) && board.shadowRoot) {
              pieces = board.shadowRoot.querySelectorAll('.piece');
            }
            if (!pieces || pieces.length < 2) return null;

            var grid = Array.from({length:8}, function(){ return Array(8).fill(null); });
            var gridScore = Array.from({length:8}, function(){ return Array(8).fill(-1); });
            pieces.forEach(function(el) {
              var cls = String(el.className || '');
              if (cls.indexOf('dragging') >= 0) return;
              var st = null;
              try { st = window.getComputedStyle ? window.getComputedStyle(el) : el.style; } catch (e) {}
              if (st && (st.display === 'none' || st.visibility === 'hidden' || parseFloat(st.opacity || '1') < 0.15)) return;
              var pm = cls.match(/\b([wb])([pnbrqk])\b/);
              var sm = cls.match(/\bsquare-(\d)(\d)\b/);
              if (pm && sm) {
                var f = parseInt(sm[1], 10) - 1;
                var r = parseInt(sm[2], 10) - 1;
                if (f >= 0 && f < 8 && r >= 0 && r < 8) {
                  var inlineStyle = String((el.getAttribute && el.getAttribute('style')) || '');
                  var score = 10;
                  if (cls.indexOf('promotion') >= 0) score += 2;
                  if (inlineStyle.indexOf('transform:') >= 0) score -= 2;
                  if (score >= gridScore[r][f]) {
                    gridScore[r][f] = score;
                    grid[r][f] = pieceChar(pm[1], pm[2]);
                  }
                }
              }
            });

            var side = null;
            var src = 'Diff';
            var selNode = document.querySelector('.node.selected, [data-ply].selected');
            if (selNode) {
              var plyAttr = selNode.getAttribute('data-ply') || (selNode.closest('[data-ply]') && selNode.closest('[data-ply]').getAttribute('data-ply'));
              if (plyAttr && !isNaN(parseInt(plyAttr, 10))) {
                side = (parseInt(plyAttr, 10) % 2 === 0) ? 'w' : 'b'; src = 'Ply';
              } else if (selNode.classList.contains('white')) { side = 'b'; src = 'List'; }
              else if (selNode.classList.contains('black')) { side = 'w'; src = 'List'; }
            }
            if (!side) {
              var allNodes = document.querySelectorAll('wc-simple-move-list .node, .move-list .node, [data-ply]');
              if (allNodes && allNodes.length > 0) {
                var last = allNodes[allNodes.length - 1];
                var lp = last.getAttribute('data-ply');
                if (lp && !isNaN(parseInt(lp, 10))) {
                  side = (parseInt(lp, 10) % 2 === 0) ? 'w' : 'b'; src = 'Ply';
                } else if (last.classList.contains('white')) { side = 'b'; src = 'List'; }
                else if (last.classList.contains('black')) { side = 'w'; src = 'List'; }
              }
            }
            var diffSide = inferTurnFromGridDiff(grid);
            if (!side && diffSide) { side = diffSide; src = 'Diff'; }
            if (!side) { side = window.__maiaLastSide || 'w'; src = window.__maiaLastSrc || 'Init'; }
            window.__maiaLastSide = side;
            window.__maiaLastSrc = src;

            return {
              site: 'Chess.com', fen: buildFen(grid, side), flipped: flipped, playerWhite: playerWhite,
              turnSrc: src, clockSec: clockSec, clockMs: clockMs, oppClockMs: oppClockMs, oppRating: oppRating,
              vw: window.innerWidth || 0, vh: window.innerHeight || 0,
              left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom,
              ownClockLeft: clocksInfo.ownRect.left, ownClockTop: clocksInfo.ownRect.top,
              ownClockRight: clocksInfo.ownRect.right, ownClockBottom: clocksInfo.ownRect.bottom,
              oppClockLeft: clocksInfo.oppRect.left, oppClockTop: clocksInfo.oppRect.top,
              oppClockRight: clocksInfo.oppRect.right, oppClockBottom: clocksInfo.oppRect.bottom,
              gameOver: ccOver.over, gameResultText: ccOver.text,
              whitePlayerName: ccWhiteName, blackPlayerName: ccBlackName
            };
          }

          function extractLichess() {
            var board = document.querySelector('cg-board');
            if (!board) return null;
            var rect = board.getBoundingClientRect();
            if (rect.width < 80 || rect.height < 80) return null;
            var host = (window.location && window.location.hostname ? window.location.hostname.toLowerCase() : '');
            var isLumichess = host.indexOf('lumichess') >= 0;
            var siteName = isLumichess ? 'Lumichess' : 'Lichess';
            var wrap = board.closest('.cg-wrap');
            var flipped = !!(wrap && wrap.classList.contains('orientation-black'));
            if (!flipped && wrap) {
              var ranksEl = wrap.querySelector('coords.ranks');
              if (ranksEl && ranksEl.classList.contains('black')) flipped = true;
            }
            var playerWhite = !flipped;
            var clocksInfo = resolveOwnAndOppClock(
              collectClocksMs(['.rclock .time', '.clock-time', '[data-cy="clock-time"]'], rect),
              playerWhite,
              flipped
            );
            var clockMs = clocksInfo.own;
            var oppClockMs = clocksInfo.opp;
            var clockSec = clockMs > 0 ? Math.ceil(clockMs / 1000) : 0;
            var oppRating = parseOpponentRating(['.ruser-top rating', '.ruser rating', '.player-top .rating', '.user-rating']);
            var liTopName = parsePlayerName(['.ruser-top .user-link', '.ruser-top a', '.player-top .user-link', '.player-top .name']);
            var liBotName = parsePlayerName(['.ruser-bottom .user-link', '.ruser-bottom a', '.player-bottom .user-link', '.player-bottom .name']);
            var liWhiteName = flipped ? liTopName : liBotName;
            var liBlackName = flipped ? liBotName : liTopName;
            var liOver = detectGameOver(false);
            var pieces = board.querySelectorAll('piece');
            if (!pieces || pieces.length < 2) return null;

            var sqW = rect.width / 8, sqH = rect.height / 8;
            var grid = Array.from({length:8}, function(){ return Array(8).fill(null); });
            pieces.forEach(function(el) {
              if (el.classList.contains('ghost')) return;
              var col = -1, row = -1;
              var st = (el.getAttribute && el.getAttribute('style')) || '';
              var tm = st.match(/translate3d\s*\(\s*(-?[0-9.]+)px\s*,\s*(-?[0-9.]+)px/) || st.match(/translate\s*\(\s*(-?[0-9.]+)px\s*,\s*(-?[0-9.]+)px/);
              if (tm) {
                col = Math.round(parseFloat(tm[1]) / sqW);
                row = Math.round(parseFloat(tm[2]) / sqH);
              } else {
                var pr = el.getBoundingClientRect();
                col = Math.round(((pr.left + pr.width * 0.5) - rect.left) / sqW - 0.5);
                row = Math.round(((pr.top + pr.height * 0.5) - rect.top) / sqH - 0.5);
              }
              if (col < 0 || col > 7 || row < 0 || row > 7) return;
              var f = flipped ? (7 - col) : col;
              var r = flipped ? row : (7 - row);
              var color = el.classList.contains('white') ? 'w' : (el.classList.contains('black') ? 'b' : '');
              var types = ['pawn','knight','bishop','rook','queen','king'];
              var type = types.find(function(t){ return el.classList.contains(t); }) || '';
              if (color && type) grid[r][f] = pieceChar(color, type);
            });

            var side = null;
            var src = 'Diff';
            if (document.querySelector('.rclock-white.running, .rclock.white.running, .rclock[data-color="white"].running')) { side = 'w'; src = 'Clk'; }
            else if (document.querySelector('.rclock-black.running, .rclock.black.running, .rclock[data-color="black"].running')) { side = 'b'; src = 'Clk'; }
            if (!side) {
              var plyEls = document.querySelectorAll('[data-ply]');
              var maxPly = 0;
              for (var pi = 0; pi < plyEls.length; pi++) {
                var pv = parseInt(plyEls[pi].getAttribute('data-ply') || '0', 10);
                if (pv > maxPly) maxPly = pv;
              }
              if (maxPly > 0) { side = (maxPly % 2 === 0) ? 'w' : 'b'; src = 'Ply'; }
            }
            if (!side) {
              var moves = document.querySelectorAll('l4x kwdb, .tview2 move, .moves move');
              if (!moves || moves.length === 0) moves = document.querySelectorAll('kwdb');
              if (moves && moves.length > 0) { side = (moves.length % 2 === 0) ? 'w' : 'b'; src = 'Ply'; }
            }
            var diffSide = inferTurnFromGridDiff(grid);
            if (!side && diffSide) { side = diffSide; src = 'Diff'; }
            if (!side) { side = window.__maiaLastSide || 'w'; src = window.__maiaLastSrc || 'Init'; }
            window.__maiaLastSide = side;
            window.__maiaLastSrc = src;

            return {
              site: siteName, fen: buildFen(grid, side), flipped: flipped, playerWhite: playerWhite,
              turnSrc: src, clockSec: clockSec, clockMs: clockMs, oppClockMs: oppClockMs, oppRating: oppRating,
              vw: window.innerWidth || 0, vh: window.innerHeight || 0,
              left: rect.left, top: rect.top, right: rect.right, bottom: rect.bottom,
              ownClockLeft: clocksInfo.ownRect.left, ownClockTop: clocksInfo.ownRect.top,
              ownClockRight: clocksInfo.ownRect.right, ownClockBottom: clocksInfo.ownRect.bottom,
              oppClockLeft: clocksInfo.oppRect.left, oppClockTop: clocksInfo.oppRect.top,
              oppClockRight: clocksInfo.oppRect.right, oppClockBottom: clocksInfo.oppRect.bottom,
              gameOver: liOver.over, gameResultText: liOver.text,
              whitePlayerName: liWhiteName, blackPlayerName: liBlackName
            };
          }

          window.__maiaLastPayloadKey = '';
          var lastTickRunAt = 0;
          var observerTimer = null;
          var rafPending = false;
          function tick(force) {
            lastTickRunAt = Date.now();
            try {
              if (document.querySelector('.dragging, piece.dragging, .piece.dragging')) {
                return;
              }
              var data = extractChessCom() || extractLichess();
              if (data && window.MaiaBridge) {
                var pKey = data.fen + '|' + data.flipped + '|' + (data.playerWhite ? 'W' : 'B') + '|' + Math.round(data.left) + ',' + Math.round(data.top) + ',' + Math.round(data.right) + '|' + Math.round((data.clockMs || 0) / 250) + '|' + Math.round((data.oppClockMs || 0) / 500) + '|' + Math.round(data.ownClockTop || 0) + '|' + data.oppRating + '|' + (data.gameOver ? '1' : '0') + '|' + (data.whitePlayerName || '') + '|' + (data.blackPlayerName || '');
                if (force === true || pKey !== window.__maiaLastPayloadKey) {
                  window.__maiaLastPayloadKey = pKey;
                  window.MaiaBridge.onBoardState(JSON.stringify(data));
                }
              }
            } catch (e) {}
          }

          window.__maiaForceTick = function() {
            if (observerTimer !== null) { clearTimeout(observerTimer); observerTimer = null; }
            tick(true);
          };
          setInterval(function() { tick(false); }, 650);
          setInterval(function() {
            if (document.visibilityState === 'visible' && (Date.now() - lastTickRunAt) > 3800) {
              tick(true);
            }
          }, 4000);
          function scheduleObservedTick() {
            if (observerTimer !== null || rafPending) return;
            var wait = Math.max(16, 75 - (Date.now() - lastTickRunAt));
            observerTimer = setTimeout(function() {
              observerTimer = null;
              if (rafPending) return;
              rafPending = true;
              requestAnimationFrame(function() {
                rafPending = false;
                tick(false);
              });
            }, wait);
          }
          var obs = new MutationObserver(function() { scheduleObservedTick(); });
          obs.observe(document.body, { childList: true, subtree: true, attributes: true, attributeFilter: ['class', 'style'] });
          tick(true);
        })();
    """.trimIndent()
}
