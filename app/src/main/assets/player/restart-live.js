(function() {
  customTvLogMediaNetwork();
  // Twitch's player may resume a live stream elsewhere than where it paused; the play waits a moment, so the pause
  // is not undone before it runs. When this does not bring the stream back, the app reloads the page.
  customTvDocs().forEach(function(doc) {
    var w = doc.defaultView;
    var handoff = w && w.__customTvAudioHandoff;
    var output = handoff && handoff.output();
    var p = output ? output.player : customTvPlayer(doc);
    if (!p || !p.pause || !p.play) return;
    customTvDiagnosticEvent(doc, doc.querySelector('video'), 'restart-request');
    if (w) w.__customTvRestartingLive = true;
    if (!output && handoff && handoff.isWanted && handoff.isWanted() && typeof customTvQualityFlow === 'function') {
      // Restarting video with the screen off stalls in the video decoder without a surface; switch straight to audio.
      handoff.request(false, null);
      customTvQualityFlow(doc).audio(true);
    } else {
      try {
        p.pause();
      } catch (e) {
        if (w) w.__customTvRestartingLive = false;
        return;
      }
    }
    setTimeout(function() {
      customTvDiagnosticEvent(doc, doc.querySelector('video'), 'restart-play');
      try {
        if (!output && typeof customTvSyncTwitchPlaying === 'function') {
          customTvSyncTwitchPlaying(doc, p);
        } else {
          p.play();
        }
      } catch (e) {
      } finally {
        if (w) w.__customTvRestartingLive = false;
      }
    }, 500);
  });
})();
