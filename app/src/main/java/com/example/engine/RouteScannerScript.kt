package com.example.engine

import android.net.Uri
import com.example.model.GameRoute
import com.example.model.RouteCategory
import org.json.JSONArray

/**
 * Read-only live DOM observer and safe action dispatcher for Cubita Life.
 * Discovers ONLY real in-game routes/links, live in-scene buttons (Tienda, Anuncios,
 * Casa, Personas cercanas, etc.), live chat/keyboard inputs, player status text, and notifications.
 */
object RouteScannerScript {

  val PERFORMANCE_BOOST_JS: String = """
    (function() {
      try {
        var styleId = 'cubita-fast-render';
        var existing = document.getElementById(styleId);
        if (existing) existing.remove();
        var style = document.createElement('style');
        style.id = styleId;
        style.textContent =
          '* { -webkit-tap-highlight-color: transparent; }' +
          'html { overscroll-behavior-y: contain; -webkit-text-size-adjust: 100%; }' +
          'html.cubita-glass-hud [data-cubita-cloaked="1"] {' +
          '  opacity: 0 !important; pointer-events: none !important; transition: opacity 140ms ease;' +
          '}';
        (document.head || document.documentElement).appendChild(style);
        window.__cubitaSetGlassHud = function(enabled) {
          try {
            var root = document.documentElement;
            if (!root) return;
            if (enabled) {
              root.classList.add('cubita-glass-hud');
            } else {
              root.classList.remove('cubita-glass-hud');
              var prev = document.querySelectorAll('[data-cubita-cloaked]');
              for (var i = 0; i < prev.length; i++) {
                prev[i].removeAttribute('data-cubita-cloaked');
              }
            }
          } catch (e) {}
        };
      } catch (e) {}
    })();
  """.trimIndent()

  fun buildGlassHudToggleJs(enabled: Boolean): String =
    "if(window.__cubitaSetGlassHud){window.__cubitaSetGlassHud($enabled);}" +
      "else if(document.documentElement){document.documentElement.classList.${if (enabled) "add" else "remove"}('cubita-glass-hud');}"

  fun buildTriggerActionJs(actionId: String): String {
    val safeId = actionId.filter { it.isLetterOrDigit() || it == '_' }
    if (safeId.isBlank()) return ""
    return """
      (function() {
        try {
          var map = window.__cubitaActions || {};
          var entry = map['$safeId'];
          if (!entry || !entry.el || !entry.el.isConnected) return false;
          var el = entry.el;
          if (typeof el.scrollIntoView === 'function') {
            el.scrollIntoView({ block: 'center', inline: 'nearest', behavior: 'smooth' });
          }
          if (entry.type === 'focus') {
            el.focus();
            if (typeof el.click === 'function') el.click();
          } else {
            el.click();
          }
          return true;
        } catch (e) {
          return false;
        }
      })();
    """.trimIndent()
  }

  val SCAN_JS: String = """
    (function() {
      try {
        var origin = window.location.origin;
        var seenUrls = new Set();
        var seenSceneLabels = new Set();
        var items = [];
        var actionMap = {};
        var actionSeq = 0;

        function cleanText(raw, maxLen) {
          var txt = (raw || '').replace(/\s+/g, ' ').trim();
          if (txt.length > maxLen) txt = txt.slice(0, maxLen).trim();
          return txt;
        }

        function isVisible(el) {
          if (!el) return false;
          if (el.disabled || el.getAttribute('aria-disabled') === 'true') return false;
          if (el.offsetParent === null && getComputedStyle(el).position !== 'fixed') return false;
          var rect = el.getBoundingClientRect();
          if (!rect || rect.width < 16 || rect.height < 16) return false;
          var st = getComputedStyle(el);
          if (st.visibility === 'hidden' || st.display === 'none' || parseFloat(st.opacity) === 0) return false;
          return true;
        }

        function cleanLabel(el, fallbackPath) {
          var txt = cleanText(
            el.getAttribute('aria-label') ||
            el.getAttribute('title') ||
            el.getAttribute('placeholder') ||
            el.innerText ||
            el.textContent,
            38
          );
          if (!txt && fallbackPath) {
            var seg = fallbackPath.split('/').filter(Boolean).pop() || 'Inicio';
            txt = seg.replace(/[-_]+/g, ' ');
            txt = txt.charAt(0).toUpperCase() + txt.slice(1);
          }
          return txt;
        }

        function pushRoute(rawHref, label, source) {
          if (!rawHref) return;
          if (rawHref.indexOf('javascript:') === 0 || rawHref.indexOf('mailto:') === 0 || rawHref.indexOf('tel:') === 0) return;
          var parsed;
          try {
            parsed = new URL(rawHref, origin);
          } catch (e) {
            return;
          }
          if (parsed.origin !== origin) return;
          var path = (parsed.pathname || '/') + (parsed.hash || '');
          if (parsed.search && parsed.search.length < 48) path += parsed.search;
          var fullUrl = parsed.origin + path;
          if (seenUrls.has(fullUrl)) return;
          var lbl = cleanText(label, 36);
          if (!lbl || lbl.length < 2) return;
          seenUrls.add(fullUrl);
          items.push({
            label: lbl,
            url: fullUrl,
            path: path,
            source: source,
            actionType: 'url',
            actionId: '',
            isLiveScene: false
          });
        }

        function pushSceneAction(el, label, source, actionType) {
          if (!isVisible(el)) return;
          var lbl = cleanText(label, 36);
          if (!lbl || lbl.length < 2) return;
          if (/^[\d\s.,×x•\-+]+$/.test(lbl)) return;
          var normKey = actionType + ':' + lbl.toLowerCase();
          if (seenSceneLabels.has(normKey)) return;
          seenSceneLabels.add(normKey);

          actionSeq += 1;
          var id = (actionType === 'focus' ? 'inp_' : 'btn_') + actionSeq;
          actionMap[id] = { el: el, type: actionType };
          items.push({
            label: lbl,
            url: origin + '/#scene_' + id,
            path: '#scene_' + id,
            source: source,
            actionType: actionType,
            actionId: id,
            isLiveScene: true
          });
        }

        // 1) Real navigable routes (<a href>, SPA data-route)
        var navAnchors = document.querySelectorAll('nav a[href], header a[href], aside a[href], [role="navigation"] a[href], [role="tablist"] a[href]');
        navAnchors.forEach(function(a) {
          pushRoute(a.getAttribute('href'), cleanLabel(a, a.getAttribute('href')), 'nav');
        });

        var allAnchors = document.querySelectorAll('a[href]');
        allAnchors.forEach(function(a) {
          if (items.length >= 26) return;
          pushRoute(a.getAttribute('href'), cleanLabel(a, a.getAttribute('href')), 'link');
        });

        var routeEls = document.querySelectorAll('[data-route], [data-href], [data-path], [data-to]');
        routeEls.forEach(function(el) {
          if (items.length >= 34) return;
          var target = el.getAttribute('data-route') || el.getAttribute('data-href') || el.getAttribute('data-path') || el.getAttribute('data-to');
          pushRoute(target, cleanLabel(el, target), 'spa');
        });

        // 2) Real live chat/search/text inputs (so tapping opens the real keyboard inside the game!)
        var inputs = document.querySelectorAll('input:not([type="hidden"]):not([type="checkbox"]):not([type="radio"]):not([type="password"]), textarea, [contenteditable="true"]');
        var inputCount = 0;
        for (var ii = 0; ii < inputs.length && inputCount < 4; ii++) {
          var inp = inputs[ii];
          if (!isVisible(inp)) continue;
          var t = (inp.getAttribute('type') || 'text').toLowerCase();
          if (t === 'submit' || t === 'button' || t === 'file' || t === 'range') continue;
          var iLabel = cleanText(
            inp.getAttribute('placeholder') ||
            inp.getAttribute('aria-label') ||
            inp.getAttribute('title') ||
            '',
            34
          );
          if (!iLabel) {
            iLabel = (t === 'search') ? 'Buscar en el juego' : 'Escribir en el juego';
          }
          pushSceneAction(inp, iLabel, 'input', 'focus');
          inputCount++;
        }

        // 3) Real live in-scene buttons (Tienda, Anuncios, Casa, Personas cercanas, etc.)
        var buttons = document.querySelectorAll('button, [role="button"], [onclick], .btn, .player-card, .nearby-player, [data-player], [data-user]');
        for (var bi = 0; bi < buttons.length && items.length < 62; bi++) {
          var btn = buttons[bi];
          if (!isVisible(btn)) continue;
          var bLabel = cleanLabel(btn, '');
          if (bLabel.length >= 2) {
            pushSceneAction(btn, bLabel, 'button', 'click');
          }
        }

        // 4) Real clickable elements (pointer cursor items like nearby players or room list entries)
        if (items.length < 62) {
          var pointerRegex = /(tienda|anuncio|casa|hogar|trabajo|empleo|negocio|moneda|dinero|remesa|banco|personaliz|ropa|avatar|mapa|viaj|persona|jugador|vecin|chat|habl|mensaje|amigo|club|boda|pareja|perfil|ajust|universidad|carro|auto|moto|menu|menú|salir|entrar|abrir|ver|comprar|vender)/i;
          var candidates = document.querySelectorAll('div, li, span, article, section');
          var limit = Math.min(candidates.length, 320);
          for (var ci = 0; ci < limit && items.length < 65; ci++) {
            var el = candidates[ci];
            if (!isVisible(el) || el.children.length > 3) continue;
            var st = getComputedStyle(el);
            if (st.cursor !== 'pointer') continue;
            var clbl = cleanLabel(el, '');
            if (clbl.length < 2 || clbl.length > 34) continue;
            if (pointerRegex.test(clbl) || el.hasAttribute('data-player') || el.hasAttribute('data-id') || el.hasAttribute('tabindex')) {
              pushSceneAction(el, clbl, 'scene', 'click');
            }
          }
        }

        // Safe client-side scene detector: 'auth' (login/signup), 'creator' (character), or 'game'.
        // NEVER reads input values or passwords — checks only URL, element existence, and headings.
        function detectSceneKind() {
          var path = ((window.location.pathname || '') + ' ' + (window.location.hash || '')).toLowerCase();
          var hasPasswordField = !!document.querySelector('input[type="password"]');
          var headingNodes = document.querySelectorAll('h1, h2, h3, [role="heading"]');
          var headingText = '';
          for (var hi = 0; hi < Math.min(headingNodes.length, 6); hi++) {
            headingText += ' ' + cleanText(headingNodes[hi].innerText || headingNodes[hi].textContent, 50).toLowerCase();
          }

          var isAuthPath = /(login|signin|sign-in|signup|sign-up|register|registro|crear-cuenta|auth|acceso|password|recuperar)/.test(path);
          var isAuthHeading = /(iniciar sesi|crear cuenta|regístrate|registrate|registrarse|olvidaste tu contrase|correo electr)/.test(headingText);
          var isCreatorPath = /(character|personaje|avatar|creator|creador|onboarding|apariencia|vestir)/.test(path);
          var isCreatorHeading = /(crea tu personaje|crear personaje|elige tu nombre|apariencia|color de piel|peinado|vestimenta|elige tu provincia|comenzar tu vida)/.test(headingText);

          var scene = 'game';
          if (hasPasswordField || isAuthPath || isAuthHeading) {
            scene = 'auth';
          } else if (isCreatorPath || isCreatorHeading) {
            scene = 'creator';
          }

          if (window.CubitaBridge && typeof window.CubitaBridge.onSceneChanged === 'function') {
            window.CubitaBridge.onSceneChanged(scene);
          }
          return scene;
        }

        var activeScene = detectSceneKind();

        // Clear previous cloak markers before rescanning so newly appearing UI is never stuck hidden
        var prevCloaked = document.querySelectorAll('[data-cubita-cloaked]');
        for (var pc = 0; pc < prevCloaked.length; pc++) {
          prevCloaked[pc].removeAttribute('data-cubita-cloaked');
        }

        // Only cloak small leaf <button> elements when user explicitly enabled Crystal HUD mode
        var hudEnabled = document.documentElement && document.documentElement.classList.contains('cubita-glass-hud');
        if (hudEnabled && activeScene === 'game') {
          var dockRegex = /^(tienda|shop|store|anuncios?|avisos?|monedas?|remesas?|banco|personalizar|ropa|avatar|trabajo|empleo|negocios?|mi casa|casa|hogar|personas?|jugadores?|chat|mensajes?|mapa|viajar)$/i;
          var cloakedCount = 0;
          var actionKeys = Object.keys(actionMap);
          for (var ak = 0; ak < actionKeys.length && cloakedCount < 6; ak++) {
            var key = actionKeys[ak];
            var entry = actionMap[key];
            if (!entry || entry.type !== 'click' || !entry.el) continue;
            var el = entry.el;
            var tag = (el.tagName || '').toLowerCase();
            if (tag !== 'button' || el.children.length > 2) continue;
            var rect = el.getBoundingClientRect();
            if (rect.width > 190 || rect.height > 64) continue;
            var txt = cleanText(el.getAttribute('aria-label') || el.getAttribute('title') || el.innerText || el.textContent, 30);
            if (!txt || !dockRegex.test(txt)) continue;
            el.setAttribute('data-cubita-cloaked', '1');
            cloakedCount++;
          }
        }

        window.__cubitaActions = actionMap;

        if (window.CubitaBridge && typeof window.CubitaBridge.onRoutesDiscovered === 'function') {
          window.CubitaBridge.onRoutesDiscovered(JSON.stringify(items));
        }

        // Live status & in-game notification reader (strictly real DOM text)
        function detectLiveStatus() {
          var statusText = '';
          var notifText = '';
          var unread = false;

          var titleMatch = (document.title || '').match(/^\((\d+)\)/);
          if (titleMatch && parseInt(titleMatch[1], 10) > 0) {
            unread = true;
            notifText = titleMatch[1] + ' notificación' + (titleMatch[1] === '1' ? '' : 'es');
          }

          var alertEls = document.querySelectorAll('[role="alert"], .toast, .toast-body, .notification, .snackbar, [data-toast], [data-notification]');
          for (var i = 0; i < alertEls.length; i++) {
            var el = alertEls[i];
            if (!el || el.offsetParent === null) continue;
            var txt = cleanText(el.innerText || el.textContent, 52);
            if (txt.length >= 3) {
              notifText = txt;
              unread = true;
              break;
            }
          }

          var statusEls = document.querySelectorAll('[role="status"], [data-status], .player-status, .user-status, .status-text, .activity-status');
          for (var j = 0; j < statusEls.length; j++) {
            var sel = statusEls[j];
            if (!sel || sel.offsetParent === null) continue;
            var stxt = cleanText(sel.innerText || sel.textContent, 30);
            if (stxt.length >= 3) {
              statusText = stxt;
              break;
            }
          }

          if (!statusText) {
            var actionRegex = /\b(caminando|hablando|trabajando|estudiando|comiendo|durmiendo|comprando|viajando|conduciendo|bailando|jugando|descansando|en casa|en linea|en línea|conectado|activo|activo ahora|cocinando|entrenando|chateando|escuchando)\b/i;
            var chips = document.querySelectorAll('span, small, p, div');
            for (var k = 0; k < Math.min(chips.length, 220); k++) {
              var node = chips[k];
              if (!node || node.children.length > 0 || node.offsetParent === null) continue;
              var t = cleanText(node.textContent, 34);
              if (t.length >= 4 && t.length <= 28 && actionRegex.test(t)) {
                statusText = t.charAt(0).toUpperCase() + t.slice(1);
                break;
              }
            }
          }

          if (!unread) {
            var badge = document.querySelector('.badge, [data-unread], .unread-count');
            if (badge && badge.offsetParent !== null) {
              var bt = cleanText(badge.textContent, 12);
              if (/^\d+$/.test(bt) && parseInt(bt, 10) > 0) {
                unread = true;
                if (!notifText) notifText = bt + ' nuevo' + (bt === '1' ? '' : 's');
              }
            }
          }

          if (window.CubitaBridge && typeof window.CubitaBridge.onLiveStatus === 'function') {
            window.CubitaBridge.onLiveStatus(statusText, notifText, unread);
          }
        }

        detectLiveStatus();

        if (!window.__cubitaLiveHooked) {
          window.__cubitaLiveHooked = true;
          var triggerScan = function() {
            if (window.__cubitaScanTimer) clearTimeout(window.__cubitaScanTimer);
            window.__cubitaScanTimer = setTimeout(function() {
              try {
                detectSceneKind();
                detectLiveStatus();
                if (window.CubitaBridge && typeof window.CubitaBridge.onNavigationChanged === 'function') {
                  window.CubitaBridge.onNavigationChanged(window.location.href, document.title || '');
                }
              } catch (e) {}
            }, 420);
          };

          var origPush = history.pushState;
          history.pushState = function() { origPush.apply(this, arguments); triggerScan(); };
          var origReplace = history.replaceState;
          history.replaceState = function() { origReplace.apply(this, arguments); triggerScan(); };
          window.addEventListener('popstate', triggerScan);
          window.addEventListener('hashchange', triggerScan);

          window.__cubitaObserverPaused = false;
          window.__cubitaSetPaused = function(paused) {
            window.__cubitaObserverPaused = !!paused;
          };
          var mo = new MutationObserver(function() {
            if (window.__cubitaObserverPaused) return;
            if (window.__cubitaNotifTimer) clearTimeout(window.__cubitaNotifTimer);
            window.__cubitaNotifTimer = setTimeout(detectLiveStatus, 900);
          });
          if (document.body) {
            mo.observe(document.body, { childList: true, subtree: true, characterData: true });
          }
        }
      } catch (e) {}
    })();
  """.trimIndent()

  fun parseRoutes(jsonPayload: String): List<GameRoute> {
    if (jsonPayload.isBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(jsonPayload)
      val seen = mutableSetOf<String>()
      buildList {
        for (i in 0 until array.length()) {
          val obj = array.optJSONObject(i) ?: continue
          val url = obj.optString("url").trim()
          val rawLabel = obj.optString("label").trim()
          val path = obj.optString("path", "/").trim().ifBlank { "/" }
          val source = obj.optString("source", "dom")
          val actionType = obj.optString("actionType", "url")
          val actionId = obj.optString("actionId", "")
          val isLiveScene = obj.optBoolean("isLiveScene", false)
          if (url.isBlank() || rawLabel.isBlank()) continue
          if (!url.startsWith("https://")) continue
          val lowerPath = path.lowercase()
          if (lowerPath.endsWith(".css") || lowerPath.endsWith(".js") || lowerPath.endsWith(".png") || lowerPath.endsWith(".jpg")) continue
          val parsed = Uri.parse(url)
          val key = if (isLiveScene) {
            "$actionType:${rawLabel.lowercase()}"
          } else {
            "${parsed.host?.lowercase()}$path"
          }
          if (!seen.add(key)) continue
          add(
            GameRoute(
              label = rawLabel,
              url = url,
              path = path,
              category = categorize(rawLabel, path, source, actionType),
              source = source,
              actionType = actionType,
              actionId = actionId,
              isLiveScene = isLiveScene,
            ),
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun categorize(
    label: String,
    path: String,
    source: String = "dom",
    actionType: String = "url",
  ): RouteCategory {
    if (actionType == "focus" || source == "input") return RouteCategory.CHAT_INPUT
    val haystack = "${label.lowercase()} ${path.lowercase()}"
    return when {
      haystack.containsAny("anuncio", "aviso", "clasificado", "oferta", "promo", "publicidad", "noticia", "evento", "banner") ->
        RouteCategory.ANNOUNCEMENT
      haystack.containsAny("tienda", "shop", "store", "mercado", "market", "compra", "buy", "bodega", "mall", "super", "tienda", "carro", "auto", "moto") ->
        RouteCategory.STORE
      haystack.containsAny("moneda", "coin", "cub", "fula", "oro", "gold", "diamant", "gem", "vip", "recarga", "banco", "bank", "dinero", "wallet", "saldo", "remesa", "pago", "loteria", "lotería") ->
        RouteCategory.CURRENCY
      haystack.containsAny("personaliz", "custom", "armario", "ropa", "skin", "outfit", "look", "avatar", "peinado", "pelo", "estilo", "closet", "wardrobe", "vestir") ->
        RouteCategory.CUSTOMIZE
      haystack.containsAny("persona", "cercan", "jugador", "vecin", "gente", "usuario", "player", "habitante", "presente", "alrededor", "quien", "quién") ->
        RouteCategory.PEOPLE
      haystack.containsAny("escrib", "teclado", "chat", "mensaje", "message", "hablar", "responder", "comentar") ->
        RouteCategory.SOCIAL
      haystack.containsAny("trabajo", "job", "work", "empleo", "negocio", "business", "oficio", "universidad", "estudio", "escuela") ->
        RouteCategory.WORK
      haystack.containsAny("casa", "home", "hogar", "decor", "mueble", "cuarto", "solar", "mascota", "pet", "apartamento", "edificio") ->
        RouteCategory.HOME
      haystack.containsAny("social", "cubagram", "amigo", "friend", "pareja", "boda", "ranking", "club", "familia") ->
        RouteCategory.SOCIAL
      haystack.containsAny("mapa", "map", "viaj", "habana", "malecon", "malecón", "prado", "provincia", "ciudad", "lugar", "taxi", "calle", "barrio") ->
        RouteCategory.MAP
      haystack.containsAny("ajust", "setting", "config", "perfil", "profile", "cuenta", "account", "notific", "ayuda", "soporte", "privacidad", "salir") ->
        RouteCategory.SETTINGS
      else -> RouteCategory.OTHER
    }
  }

  private fun String.containsAny(vararg tokens: String): Boolean = tokens.any { this.contains(it) }
}
