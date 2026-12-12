(function() {
  function isTwitchButtonPaused(btn) {
    var state = (btn.getAttribute('data-a-player-state') || '').toLowerCase();
    var label = (btn.getAttribute('aria-label') || '').toLowerCase();
    if (state === 'playing' || label.indexOf('pause') !== -1 || label.indexOf('пауза') !== -1) {
      return false;
    }
    if (state === 'paused' || label.indexOf('play') !== -1 || label.indexOf('воспроизвед') !== -1) {
      return true;
    }
    return false;
  }
  function pause(doc, v) {
    var btn = doc.querySelector('[data-a-target="player-play-pause-button"]');
    if (btn && !isTwitchButtonPaused(btn)) {
      try { btn.click(); } catch (e) {}
    }
    if (v && !v.paused) {
      try { v.pause(); } catch (e) {}
    }
  }
  function go(doc) {
    if (!doc) return;
    var w = doc.defaultView;
    if (w && w.__customTvStopped) return;
    if (w) {
      w.__customTvUserPaused = true;
      if (w.__customTvAudioHandoff && w.__customTvAudioHandoff.command(false)) return;
    }
    var v = doc.querySelector('video');
    if (v && v.__customTvQuickResumeTimer) {
      clearTimeout(v.__customTvQuickResumeTimer);
      v.__customTvQuickResumeTimer = null;
    }
    if (w) w.__customTvRestartingLive = false;
    customTvDiagnosticEvent(doc, v, 'pause-request');
    if (v && v.paused) {
      // A fade in that still waits for the stream to play is not wanted any more.
      customTvFadeStop(v);
      return;
    }
    if (!v) {
      pause(doc, v);
      return;
    }
    // Twitch's player pauses once the sound has faded out. The paused video gets its full volume back, so a play
    // that does not come through the app still has sound.
    customTvFade(v, 0, function() {
      if (!v.paused) pause(doc, v);
      v.volume = 1;
    });
  }
  customTvDocs().forEach(go);
})();
