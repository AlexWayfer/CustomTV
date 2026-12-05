(function(nextPage) {
  // Leave a newly started document untouched if its own page ID is already installed.
  if (window.__customTvPage && window.__customTvPage === nextPage) return;
  if (!window.__customTvPage && (!window.location || window.location.href === 'about:blank')) return;
  function silenceMedia(media) {
    if (!media) return;
    customTvFadeStop(media);
    try {
      var nativeVolume = customTvVolumeProperty(media);
      customTvLetGoVolume(media, 0);
      if (nativeVolume && nativeVolume.set) nativeVolume.set.call(media, 0);
      Object.defineProperty(media, 'volume', {
        configurable: true,
        get: function() { return 0; },
        set: function() {},
      });
    } catch (e) {
      try { media.volume = 0; } catch (e2) {}
    }
    try {
      media.muted = true;
      Object.defineProperty(media, 'muted', {
        configurable: true,
        get: function() { return true; },
        set: function() {},
      });
    } catch (e) {}
    try { media.pause(); } catch (e) {}
    try { media.srcObject = null; } catch (e) {}
    try { if (media.removeAttribute) media.removeAttribute('src'); } catch (e) {}
    try { if (media.load) media.load(); } catch (e) {}
  }
  customTvDocs().forEach(function(doc) {
    if (!doc) return;
    var w = doc.defaultView;
    if (w) {
      if (w.__customTvPage && w.__customTvPage === nextPage) return;
      w.__customTvStopped = true;
      w.__customTvRestartingLive = true;
      if (w.__customTvAudioHandoff && w.__customTvAudioHandoff.stop) {
        try { w.__customTvAudioHandoff.stop(); } catch (e) {}
      }
      if (w.HTMLMediaElement && w.HTMLMediaElement.prototype) {
        w.HTMLMediaElement.prototype.play = function() {
          silenceMedia(this);
          return Promise.resolve();
        };
      }
    }
    var p = customTvPlayer(doc);
    if (p) {
      try { if (p.setMuted) p.setMuted(true); } catch (e) {}
      try { if (p.pause) p.pause(); } catch (e) {}
    }
    var media = doc.querySelectorAll ? doc.querySelectorAll('video, audio') : [];
    for (var i = 0; i < media.length; i++) silenceMedia(media[i]);
  });
})
