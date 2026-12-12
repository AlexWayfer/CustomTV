(function(source) {
  function isAdBreak(doc) {
    if (!doc || !doc.querySelector) return false;
    if (doc.querySelector('[data-a-target*="ad-notice"], [data-a-target*="video-ad"], ' +
        '[data-test-selector*="ad-"], [class*="ad-overlay"], [class*="video-ads"]')) {
      return true;
    }
    var labeled = doc.querySelectorAll('[aria-label]');
    for (var i = 0; i < labeled.length; i++) {
      var a = (labeled[i].getAttribute('aria-label') || '').toLowerCase();
      if (a.indexOf('advertisement') !== -1 || a.indexOf('ad break') !== -1 ||
          a.indexOf('реклам') !== -1) {
        return true;
      }
    }
    return false;
  }
  function isLiveStream(doc, w) {
    var search = (w && w.location && w.location.search) || (doc.location && doc.location.search) ||
      (typeof location !== 'undefined' && location.search) || '';
    return !/[?&](video|clip)=/.test(search);
  }
  function clearRestartTimer(v) {
    if (v && v.__customTvQuickResumeTimer) {
      clearTimeout(v.__customTvQuickResumeTimer);
      v.__customTvQuickResumeTimer = null;
    }
  }
  function isTwitchButtonPaused(btn) {
    if (!btn) return true;
    var state = (btn.getAttribute('data-a-player-state') || '').toLowerCase();
    var label = (btn.getAttribute('aria-label') || '').toLowerCase();
    if (state === 'playing' || label.indexOf('pause') !== -1 || label.indexOf('пауза') !== -1) {
      return false;
    }
    if (state === 'paused' || label.indexOf('play') !== -1 || label.indexOf('воспроизвед') !== -1) {
      return true;
    }
    return true;
  }
  function resume(doc, v, w) {
    clearRestartTimer(v);
    if (w) w.__customTvRestartingLive = false;
    var diagnostic = customTvDiagnosticCommand(doc, 'play', source);
    diagnostic(v, 'request');
    if (isAdBreak(doc)) {
      diagnostic(v, 'ad-skipped');
      return;
    }
    var btn = doc.querySelector('[data-a-target="player-play-pause-button"]');
    var twitchPaused = isTwitchButtonPaused(btn);
    // The sound starts silent and fades in once the video plays.
    if (v) customTvFade(v, 1, function() { customTvFullVolume(doc); });
    if (btn && twitchPaused) {
      diagnostic(v, 'button-before');
      try {
        btn.click();
        diagnostic(v, 'button-after');
      } catch (e) {
        diagnostic(v, 'button-failed');
      }
    }
    if (v && v.paused) {
      try {
        v.muted = false;
        v.defaultMuted = false;
        v.playsInline = true;
        diagnostic(v, 'native-before');
        var p = v.play();
        diagnostic(v, 'native-after');
        if (p && p.then) p.then(function() {
          diagnostic(v, 'native-resolved');
        }, function() {
          diagnostic(v, 'native-rejected');
        });
      } catch (e) {
        diagnostic(v, 'native-failed');
      }
    }
  }
  function go(doc) {
    if (!doc) return;
    var w = doc.defaultView;
    if (w && w.__customTvStopped) return;
    if (w) {
      w.__customTvUserPaused = false;
      try {
        if (w.navigator && w.navigator.mediaSession) {
          w.navigator.mediaSession.playbackState = 'playing';
        }
      } catch (e) {}
      if (w.__customTvAudioHandoff && w.__customTvAudioHandoff.command(true)) return;
    }
    var v = doc.querySelector('video');
    if (v && !v.paused) {
      if (customTvFadingOut(v) && isLiveStream(doc, w)) {
        // On a live stream, a quick pause-play still has to pause Twitch's player so it buffers the live edge again.
        if (w) w.__customTvRestartingLive = true;
        var pauseBtn = doc.querySelector('[data-a-target="player-play-pause-button"]');
        if (pauseBtn) {
          try { pauseBtn.click(); } catch (e) {}
        }
        if (!v.paused) {
          try { v.pause(); } catch (e) {}
        }
        customTvFade(v, 1, function() { customTvFullVolume(doc); });
        clearRestartTimer(v);
        v.__customTvQuickResumeTimer = setTimeout(function() {
          v.__customTvQuickResumeTimer = null;
          if (w && (w.__customTvStopped || w.__customTvUserPaused)) {
            w.__customTvRestartingLive = false;
            return;
          }
          resume(doc, v, w);
        }, 200);
        return;
      }
      if (source !== 'background') customTvDiagnosticCommand(doc, 'play', source)(v, 'already-playing');
      // A pause that still fades out turns back; Twitch's player has not paused yet.
      if (customTvFadingOut(v)) {
        customTvFade(v, 1, function() { customTvFullVolume(doc); });
      } else {
        var p = typeof customTvPlayer === 'function' && customTvPlayer(doc);
        if (p && p.isPaused && p.isPaused()) {
          var syncBtn = doc.querySelector('[data-a-target="player-play-pause-button"]');
          if (syncBtn && isTwitchButtonPaused(syncBtn)) {
            try { syncBtn.click(); } catch (e) {}
          } else if (p.play) {
            try { p.play(); } catch (e) {}
          }
        }
      }
      return;
    }
    resume(doc, v, w);
  }
  customTvDocs().forEach(go);
})
