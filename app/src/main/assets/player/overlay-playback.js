var customTvOverlayPlayback = window.__customTvOverlayPlayback || (window.__customTvOverlayPlayback = (function() {
  var AUDIENCE_GATE = customTvOverlayPageState.AUDIENCE_GATE;
  var recordingPage = customTvOverlayPageState.recordingPage;
  var clipPage = customTvOverlayPageState.clipPage;
  // A live stream can stall on a gap in its buffer while Twitch's player still reports it as playing, with no error:
  // the app watches the position and the latency every tick.
  var segmentRetryTimer = null;

  function playerDoc() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      if (docs[i].querySelector && docs[i].querySelector('video')) return docs[i];
    }
    return docs[0];
  }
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
  function notifyPlayback(playing) {
    if (customTvOverlayPageState.isReportedOffline()) return;
    try { CustomTvPlayback.onState(playing); } catch (e) {}
  }
  function notifyBuffering(buffering) {
    if (customTvOverlayPageState.isReportedOffline()) return;
    try { CustomTvPlayback.onBuffering(!!buffering); } catch (e) {}
  }
  function notifyInterrupted() {
    try { CustomTvPlayback.onInterrupted(); } catch (e) {}
  }
  // A clip plays with sound, though its embed starts muted whatever the URL asks, and over and over: at its end
  // Twitch covers it with recommendations, and nothing plays on from there. Each once per video, so a mute the user
  // chooses stays. Twitch plays a clip muted under its audience gate and keeps it muted once the viewer accepts, so
  // the sound waits for the gate to go. The gate can show a moment after playback starts and mute a clip that was
  // already turned up; that one is turned up again once the gate goes.
  function setUpClip(doc, v) {
    if (!clipPage) return;
    var p = customTvPlayer(doc);
    if (!p || !p.setLooping || !p.setMuted) return;
    if (!v.__customTvClipLooped) {
      v.__customTvClipLooped = true;
      p.setLooping(true);
    }
    if (doc.querySelector(AUDIENCE_GATE)) {
      v.__customTvClipUnmuted = false;
      return;
    }
    if (v.__customTvClipUnmuted) return;
    v.__customTvClipUnmuted = true;
    if (p.isMuted && p.isMuted()) p.setMuted(false);
  }
  function notifyPosition(v) {
    if (!recordingPage || !v || !isFinite(v.currentTime) || v.currentTime < 0) return;
    try { CustomTvPlayback.onPosition(v.currentTime); } catch (e) {}
  }
  function notifySeek(v) {
    if (!v || !isFinite(v.currentTime) || v.currentTime < 0) return;
    try { CustomTvPlayback.onSeek(v.currentTime); } catch (e) {}
  }
  function notifyLiveTick(doc, v, adBreak, retryDeadline) {
    if (recordingPage || !doc || !v || !isFinite(v.currentTime) || v.currentTime < 0) return;
    var handoff = doc.defaultView && doc.defaultView.__customTvAudioHandoff;
    // The search walks the page's React tree, so the player found stays on its video.
    var p = v.__customTvPlayer || (v.__customTvPlayer = customTvPlayer(doc));
    var latency = -1;
    var state = '';
    try {
      if (p && p.getLiveLatency) latency = p.getLiveLatency();
      if (p && p.getState) state = String(p.getState());
    } catch (e) {}
    if (typeof latency !== 'number' || !isFinite(latency)) latency = -1;
    var ranges = [];
    try {
      for (var i = 0; i < v.buffered.length; i++) {
        ranges.push('[' + v.buffered.start(i).toFixed(1) + ', ' + v.buffered.end(i).toFixed(1) + ']');
      }
    } catch (e) {}
    // The bridge receives ad break, pending playlist, playback buffer, retry eligibility and slow network as flags.
    var flags = adBreak ? 1 : 0;
    if (retryDeadline) flags |= 16;
    var retry = null;
    try {
      var bufferedAhead = customTvBufferedAhead(v);
      if (customTvWaitingForPlaylist(bufferedAhead)) flags |= 2;
      if (customTvHasPlaybackBuffer(v, state, bufferedAhead)) flags |= 4;
      if (customTvSlowMediaNetwork()) flags |= 32;
      retry = (!handoff || !handoff.isParallel()) && customTvSegmentRetry();
      if (retry && customTvCanWaitForSegmentRetry(bufferedAhead)) {
        flags |= 8;
        if (segmentRetryTimer === null) {
          segmentRetryTimer = setTimeout(function() {
            segmentRetryTimer = null;
            var currentDoc = playerDoc();
            if (currentDoc === doc && currentDoc.querySelector('video') === v) {
              notifyLiveTick(doc, v, isAdBreak(doc), true);
            }
          }, retry.remaining);
        }
      }
    } catch (e) {}
    var canRetryPlaylist = false;
    try {
      var status = retry ? flags + ':' + retry.id : String(flags);
      canRetryPlaylist = CustomTvPlayback.onLiveTick(v.currentTime, latency, state, ranges.join(' '), status);
    } catch (e) {}
    try {
      if (!retryDeadline && !adBreak && (!handoff || !handoff.isParallel()) && !v.seeking &&
          (state === 'Playing' || state === 'Buffering') &&
          p && p.isPaused && !p.isPaused()) {
        customTvRetrySlowSegment(bufferedAhead);
        if (v.currentTime > 0) customTvRetrySlowPlaylist(bufferedAhead, canRetryPlaylist);
      }
    } catch (e) {}
  }
  function notifyPlayerReady() {
    try { CustomTvPlayback.onPlayerReady(); } catch (e) {}
  }
  function hasRenderedFrame(v, auxiliaryAudio) {
    // Sound only has no frames at all; playing sound counts then.
    var picture = customTvQualityHasPicture(v && v.videoWidth, v && v.videoHeight,
      auxiliaryAudio || !!window.__customTvAudioOnlyRequested);
    // A video that fades out to the app's pause still plays, but the app already counts it as paused.
    return v && !v.paused && !customTvFadingOut(v) && v.readyState >= 3 && picture && v.currentTime > 0;
  }
  // A video that buffers is paused too, while Twitch's player still means to play it; only its own pause counts.
  // Without the player at hand, a paused video counts as before.
  function pausedByViewer(doc) {
    var p = doc && customTvPlayer(doc);
    if (!p || !p.isPaused) return true;
    try { return p.isPaused(); } catch (e) { return true; }
  }
  function bufferingPause(doc, v) {
    var p = doc && customTvPlayer(doc);
    var state = '';
    try {
      if (p && p.getState) state = String(p.getState());
    } catch (e) {}
    return state === 'Buffering' || !!(v && (v.seeking || v.readyState < 3));
  }
  function notifyPlaybackIfRendered(v) {
    var doc = v && v.ownerDocument;
    var owner = doc && doc.defaultView;
    var handoff = owner && owner.__customTvAudioHandoff;
    if (handoff && handoff.output()) return;
    if (!hasRenderedFrame(v)) return;
    if (!isAdBreak(doc) && (!owner || (!owner.__customTvUserPaused && !owner.__customTvRestartingLive)) &&
        typeof customTvTwitchButtonState === 'function' && typeof customTvSyncTwitchPlaying === 'function') {
      var btn = doc && doc.querySelector && doc.querySelector('[data-a-target="player-play-pause-button"]');
      if (btn && !btn.disabled && customTvTwitchButtonState(btn) === 'paused') {
        customTvSyncTwitchPlaying(doc, v.__customTvPlayer || null);
      }
    }
    notifyPlayback(true);
  }
  function armPlaybackSync(targetDoc) {
    if (!targetDoc || !targetDoc.documentElement || targetDoc.documentElement.__customTvSync) return;
    targetDoc.documentElement.__customTvSync = true;
    function bind(v) {
      if (v.__customTvBound) return;
      v.__customTvBound = true;
      customTvDiagnosticEvent(targetDoc, v, 'bound');
      ['playing', 'pause', 'seeking', 'seeked', 'emptied', 'ended', 'error'].forEach(function(event) {
        v.addEventListener(event, function() {
          customTvDiagnosticEvent(targetDoc, v, event);
          customTvDiagnosticTick(targetDoc, v, !recordingPage);
        });
      });
      notifyPlayerReady();
      // A video that has not started yet fades its sound in as it starts, as after the app's pause.
      if (v.paused) customTvFade(v, 1, function() { customTvFullVolume(targetDoc); });
      v.addEventListener('playing', function() {
        setUpClip(targetDoc, v);
        notifyPlaybackIfRendered(v);
      });
      var lastClipTime = 0;
      v.addEventListener('ended', function() {
        if (clipPage && window.customTvOverlayChrome && customTvOverlayChrome.onClipLoopRestart) {
          customTvOverlayChrome.onClipLoopRestart();
        }
      });
      v.addEventListener('timeupdate', function() {
        if (clipPage && isFinite(v.currentTime)) {
          if (lastClipTime > 1 && v.currentTime < 0.5 &&
              window.customTvOverlayChrome && customTvOverlayChrome.onClipLoopRestart) {
            customTvOverlayChrome.onClipLoopRestart();
          }
          lastClipTime = v.currentTime;
        }
        setUpClip(targetDoc, v);
        notifyPlaybackIfRendered(v);
        notifyPosition(v);
      });
      function reportBufferingIfNeeded() {
        var owner = targetDoc.defaultView;
        var handoff = owner && owner.__customTvAudioHandoff;
        if (handoff && handoff.output()) return;
        if (isAdBreak(targetDoc)) return;
        if (hasRenderedFrame(v)) return;
        if ((owner && owner.__customTvRestartingLive) || bufferingPause(targetDoc, v) ||
            !v.paused || !pausedByViewer(targetDoc)) {
          notifyBuffering(true);
        }
      }
      v.addEventListener('waiting', reportBufferingIfNeeded);
      v.addEventListener('stalled', reportBufferingIfNeeded);
      v.addEventListener('seeking', function() { notifySeek(v); });
      v.addEventListener('seeked', function() {
        notifyPosition(v);
        notifySeek(v);
        reportBufferingIfNeeded();
      });
      v.addEventListener('pause', function() {
        var owner = targetDoc.defaultView;
        if (owner && owner.__customTvRestartingLive) {
          notifyBuffering(true);
          return;
        }
        var handoff = owner && owner.__customTvAudioHandoff;
        if (handoff && handoff.output()) return;
        if (isAdBreak(targetDoc)) return;
        // Twitch still means to play: the video buffers, or another app took the sound away.
        if (!pausedByViewer(targetDoc)) {
          if (bufferingPause(targetDoc, v)) notifyBuffering(true);
          else notifyInterrupted();
          return;
        }
        notifyPlayback(false);
      });
      notifyPlaybackIfRendered(v);
    }
    function scan() {
      var videos = targetDoc.querySelectorAll('video');
      for (var i = 0; i < videos.length; i++) bind(videos[i]);
    }
    scan();
    var obs = new MutationObserver(scan);
    obs.observe(targetDoc.documentElement, { childList: true, subtree: true });
  }

  return {
    playerDoc: playerDoc,
    isAdBreak: isAdBreak,
    notifyPlayback: notifyPlayback,
    notifyBuffering: notifyBuffering,
    notifyLiveTick: notifyLiveTick,
    hasRenderedFrame: hasRenderedFrame,
    pausedByViewer: pausedByViewer,
    bufferingPause: bufferingPause,
    notifyPlaybackIfRendered: notifyPlaybackIfRendered,
    armPlaybackSync: armPlaybackSync,
  };
})());
