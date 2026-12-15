// Helpers the player scripts share. TwitchPlayerScripts runs this file before each script, so they are there after
// the page reloads too.

// The page and the documents of its iframes that the page may read.
var customTvDocs = function() {
  var docs = [document];
  var iframes = document.querySelectorAll('iframe');
  for (var i = 0; i < iframes.length; i++) {
    try {
      var d = iframes[i].contentDocument;
      if (d && docs.indexOf(d) < 0) docs.push(d);
    } catch (e) {}
  }
  return docs;
};

var customTvDisclosureSelector = '.disclosure-tool, [class*="disclosure-tool"], .dt-attach-top-right';

var customTvApplyDisclosureRoom = function(doc) {
  if (!doc || !doc.documentElement || !doc.documentElement.style) return;
  var room = window.__customTvDisclosureRoom;
  var top = room ? room.top : 8;
  var alignStart = !!(room && room.alignStart);
  var start = room ? room.start : 52;
  var end = room ? room.end : 52;
  var span = start + end;
  var style = doc.documentElement.style;
  style.setProperty('--customtv-disclosure-top', top + 'px');
  style.setProperty('--customtv-disclosure-left', alignStart ? (start + 'px') : 'auto');
  style.setProperty('--customtv-disclosure-right', alignStart ? 'auto' : (end + 'px'));
  style.setProperty('--customtv-disclosure-justify', alignStart ? 'start' : 'end');
  style.setProperty('--customtv-disclosure-card-left', alignStart ? '0px' : 'auto');
  style.setProperty('--customtv-disclosure-card-right', alignStart ? 'auto' : '0px');
  style.setProperty('--customtv-disclosure-span', span + 'px');
};

// A failed main stylesheet can leave a non-null but empty link.sheet. Check the actual layout, then let the
// browser reload the same public asset independently. The retry link lives in head, outside Twitch's React tree.
var customTvRestorePlayerStyles = function(doc) {
  if (!doc || doc.readyState !== 'complete' || !doc.defaultView || !doc.defaultView.getComputedStyle) return;
  var video = doc.querySelector('video');
  if (!video) return;
  function applied() {
    var currentVideo = doc.querySelector('video');
    return currentVideo && doc.defaultView.getComputedStyle(currentVideo).position === 'absolute' &&
      doc.defaultView.getComputedStyle(doc.documentElement).position === 'relative';
  }
  var state = doc.__customTvPlayerStyles;
  if (applied()) {
    if (state && state.pending) state.cancel();
    if (state && state.missing) {
      state.missing = false;
      customTvDiagnosticEvent(doc, video, 'stylesheet-restored');
    }
    return;
  }
  var links = doc.querySelectorAll('link[rel="stylesheet"]');
  var source;
  for (var i = 0; i < links.length; i++) {
    if (links[i].id === 'customtv-player-styles') continue;
    try {
      var url = new URL(links[i].href);
      if (url.origin === 'https://assets.twitch.tv' && !url.search && !url.hash &&
          /^\/assets\/player-main-[a-zA-Z0-9-]+\.css$/.test(url.pathname)) {
        source = links[i];
        break;
      }
    } catch (e) {}
  }
  if (!source) return;
  if (!state || state.url !== source.href) {
    if (state && state.pending) state.cancel();
    if (state && state.loaded) state.loaded.remove();
    state = doc.__customTvPlayerStyles = { url: source.href, retryAt: 0, pending: null, loaded: null, missing: false };
  }
  var now = Date.now();
  if (state.pending || now < state.retryAt) return;
  // One request at a time, each with a deadline; a bad cache entry must not be reused on the next attempt.
  var LOAD_TIMEOUT_MS = 10000;
  var RETRY_INTERVAL_MS = 30000;
  state.retryAt = now + RETRY_INTERVAL_MS;
  if (!state.missing) {
    state.missing = true;
    customTvDiagnosticEvent(doc, video, 'stylesheet-missing');
  }
  var retry = doc.createElement('link');
  retry.id = 'customtv-player-styles';
  retry.rel = 'stylesheet';
  retry.crossOrigin = source.crossOrigin;
  retry.referrerPolicy = source.referrerPolicy;
  var target = new URL(source.href);
  target.searchParams.set('customtv_styles', String(now));
  retry.href = target.href;
  state.pending = retry;
  function finish(event, keep) {
    if (state.pending !== retry) return;
    clearTimeout(timeout);
    retry.onload = retry.onerror = null;
    state.pending = null;
    if (keep) {
      if (state.loaded) state.loaded.remove();
      state.loaded = retry;
    } else retry.remove();
    if (event === 'stylesheet-restored') state.missing = false;
    if (event) customTvDiagnosticEvent(doc, doc.querySelector('video'), event);
  }
  state.cancel = function() { finish(null, false); };
  retry.onload = function() {
    var healthy = applied();
    finish(healthy ? 'stylesheet-restored' : 'stylesheet-unapplied', healthy);
  };
  retry.onerror = function() { finish('stylesheet-network-error', false); };
  var timeout = setTimeout(function() { finish('stylesheet-timeout', false); }, LOAD_TIMEOUT_MS);
  (doc.head || doc.documentElement).appendChild(retry);
};

// Twitch's media player behind the video of [doc], found through the React fiber of the video or a div around it.
var customTvPlayer = function(doc) {
  var nodes = [doc.querySelector('video')].concat([].slice.call(doc.querySelectorAll('div')));
  for (var i = 0; i < nodes.length; i++) {
    var n = nodes[i];
    if (!n) continue;
    var key = Object.keys(n).find(function(k) { return k.indexOf('__reactFiber') === 0; });
    if (!key) continue;
    for (var f = n[key], depth = 0; f && depth < 80; f = f.return, depth++) {
      if (f.memoizedProps && f.memoizedProps.mediaPlayerInstance) {
        return f.memoizedProps.mediaPlayerInstance;
      }
    }
  }
  return null;
};

// Sets the player's own volume to full, so only the system volume and the mute button change the loudness.
var customTvFullVolume = function(doc) {
  var p = customTvPlayer(doc);
  if (p && p.setVolume && p.getVolume && p.getVolume() < 1) p.setVolume(1);
};

// How often a fade sets the volume.
var CUSTOM_TV_FADE_STEP_MS = 16;

// How long the sound fades in or out, as the app tells the page on every load ahead of the other scripts: 0 with
// the app's Smooth sound off, and no fade before the app has told it.
var customTvFadeMs = function() {
  var ms = window.__customTvFadeMs;
  return typeof ms === 'number' && ms > 0 ? ms : 0;
};

// The volume property of the page that [v] belongs to, which reads and writes the video's volume past a fade's hold.
var customTvVolumeProperty = function(v) {
  var w = (v.ownerDocument && v.ownerDocument.defaultView) || window;
  return Object.getOwnPropertyDescriptor(w.HTMLMediaElement.prototype, 'volume');
};

// Twitch's player sets the video's volume on its own: to silence once it has paused, and back to its volume as it
// plays again, before the video has sound. While a fade runs, the fade owns the volume: a write from anyone else
// waits in the fade's [wanted] until the fade lets go.
var customTvHoldVolume = function(v) {
  if (v.__customTvVolumeHeld) return;
  v.__customTvVolumeHeld = true;
  var native = customTvVolumeProperty(v);
  Object.defineProperty(v, 'volume', {
    configurable: true,
    get: function() { return native.get.call(v); },
    set: function(value) {
      var fade = v.__customTvFade;
      if (fade) fade.wanted = value;
      else native.set.call(v, value);
    },
  });
};

// Gives the video's volume back to everyone, set to [value] when there is one.
var customTvLetGoVolume = function(v, value) {
  if (v.__customTvVolumeHeld) {
    delete v.volume;
    v.__customTvVolumeHeld = false;
  }
  if (value !== undefined) v.volume = value;
};

// Fades the sound of the video [v] in to full ([to] is 1) or out to silence ([to] is 0), then calls [done]. The
// level moves evenly. A fade in sets the volume to the level, so the sound comes back at once; a fade out sets it to
// the level's square, which the ear hears as an even fall. A fade the other way turns around where the sound is, so
// it takes only the part of the time it has to go back; one the same way leaves the running fade alone. A fade in
// waits for the video to play, so it does not pass while the stream loads. Without a fade length, the volume stays
// as Twitch's player sets it and [done] runs at once.
var customTvFade = function(v, to, done) {
  var fade = v.__customTvFade;
  if (fade && fade.to === to) return;
  var fadeMs = customTvFadeMs();
  if (fadeMs === 0) {
    customTvFadeStop(v);
    if (done) done();
    return;
  }
  function volumeAt(level) {
    return to === 1 ? level : level * level;
  }
  var native = customTvVolumeProperty(v);
  // A fade in from silence starts at nothing; any other starts at the level its own curve gives the sound now.
  var volume = native.get.call(v);
  var level = to === 1 ? (fade ? volume : 0) : Math.sqrt(volume);
  var wanted = fade ? fade.wanted : undefined;
  if (fade) {
    clearInterval(fade.timer);
    if (fade.waiting) v.removeEventListener('playing', fade.waiting);
  }
  fade = { to: to, level: level, timer: null, waiting: null, wanted: wanted };
  v.__customTvFade = fade;
  customTvHoldVolume(v);
  native.set.call(v, volumeAt(level));
  function start() {
    fade.waiting = null;
    var from = fade.level;
    var ms = fadeMs * Math.abs(to - from);
    var began = Date.now();
    fade.timer = setInterval(function() {
      var t = ms > 0 ? Math.min(1, (Date.now() - began) / ms) : 1;
      fade.level = from + (to - from) * t;
      native.set.call(v, volumeAt(fade.level));
      if (t < 1) return;
      clearInterval(fade.timer);
      v.__customTvFade = null;
      // A fade in ends at what Twitch's player asked for meanwhile, such as silence when it paused; a fade out keeps
      // the silence, so a write that came on the way does not sound before [done] pauses the video.
      customTvLetGoVolume(v, to === 1 ? (fade.wanted === undefined ? 1 : fade.wanted) : undefined);
      if (done) done();
    }, CUSTOM_TV_FADE_STEP_MS);
  }
  if (to === 1 && v.paused) {
    fade.waiting = start;
    v.addEventListener('playing', start, { once: true });
  } else {
    start();
  }
};

// Drops the fade of [v] without its end and gives the video the volume Twitch's player asked for, or full.
var customTvFadeStop = function(v) {
  var fade = v.__customTvFade;
  if (!fade) return;
  clearInterval(fade.timer);
  if (fade.waiting) v.removeEventListener('playing', fade.waiting);
  v.__customTvFade = null;
  customTvLetGoVolume(v, fade.wanted === undefined ? 1 : fade.wanted);
};

// Whether the sound of [v] fades in or out now.
var customTvFading = function(v) {
  return !!(v && v.__customTvFade);
};

// Whether [v] fades out to the app's pause: it still plays, but the viewer has paused it.
var customTvFadingOut = function(v) {
  return !!(v && v.__customTvFade && v.__customTvFade.to === 0);
};

// Reads Twitch's bottom-left play/pause button state: 'playing', 'paused', or '' when unknown.
var customTvTwitchButtonState = function(btn) {
  if (!btn) return '';
  var state = (btn.getAttribute('data-a-player-state') || '').toLowerCase();
  var label = (btn.getAttribute('aria-label') || '').toLowerCase();
  if (state === 'playing' || label.indexOf('pause') !== -1 || label.indexOf('пауза') !== -1) {
    return 'playing';
  }
  if (state === 'paused' || label.indexOf('play') !== -1 || label.indexOf('воспроизвед') !== -1) {
    return 'paused';
  }
  return '';
};

// Resyncs Twitch's React playback state (and media player) when playback is active or resuming.
// Clicking the button in its paused state calls Twitch's play({reason: "user_click"}) rather than toggling.
var customTvSyncTwitchPlaying = function(doc, player) {
  var btn = doc && doc.querySelector && doc.querySelector('[data-a-target="player-play-pause-button"]');
  if (btn && !btn.disabled && customTvTwitchButtonState(btn) === 'paused') {
    var now = Date.now();
    if (!btn.__customTvSyncClickAt || now - btn.__customTvSyncClickAt >= 400) {
      btn.__customTvSyncClickAt = now;
      try { btn.click(); } catch (e) {}
    }
    if (player && player.isPaused && player.isPaused() && player.play) {
      try { player.play(); } catch (e) {}
    }
    return true;
  }
  if (player && player.isPaused && player.isPaused() && player.play) {
    try { player.play(); } catch (e) {}
    return true;
  }
  return false;
};
