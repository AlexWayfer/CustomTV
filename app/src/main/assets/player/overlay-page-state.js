var customTvOverlayPageState = window.__customTvOverlayPageState || (window.__customTvOverlayPageState = (function() {
  var OFFLINE_EMBED = '.offline-embeds';
  // The full-player "Start Watching" gate also says "certain audiences"; it stays where Twitch puts it.
  var AUDIENCE_GATE = '[data-a-target="content-classification-gate-overlay"]';
  // Only a recording or a clip reads the position; a live stream would pay a bridge call per timeupdate.
  var recordingPage = /[?&](video|clip)=/.test(location.search);
  var clipPage = /[?&]clip=/.test(location.search);
  // An offline screen can appear after hours of playback, and the same page can go live again.
  var reportedOffline = false;
  // Twitch's audience gate waits for a tap, and a stream, a recording, or a clip may not start under it, while the
  // app shows the page only once the video plays: the app shows it for the gate.
  var reportedAudienceGate = false;

  function visible(el) {
    if (!el || !el.getBoundingClientRect) return false;
    var r = el.getBoundingClientRect();
    var s = el.ownerDocument && el.ownerDocument.defaultView &&
      el.ownerDocument.defaultView.getComputedStyle(el);
    return r.width > 0 && r.height > 0 && (!s || (s.display !== 'none' && s.visibility !== 'hidden'));
  }
  function isReloadButton(el) {
    var target = (el.getAttribute('data-a-target') || '').toLowerCase();
    if (target.indexOf('reload') !== -1 || target.indexOf('retry') !== -1) return true;
    // The error gate's button has no stable attribute and a localized label;
    // the gate's text carries the error code ("#2000") in every language.
    var gate = el.closest && el.closest('[data-a-target="player-overlay-content-gate"]');
    return !!gate && /#\d+/.test(gate.textContent || '');
  }
  function playerErrorButton() {
    var docs = customTvDocs();
    for (var d = 0; d < docs.length; d++) {
      var buttons = docs[d].querySelectorAll('button, [role="button"]');
      for (var b = 0; b < buttons.length; b++) {
        if (isReloadButton(buttons[b]) && visible(buttons[b])) return buttons[b];
      }
    }
    return null;
  }
  function armPlayerReload() {
    var button = playerErrorButton();
    if (!button || button.__customTvReloadBound) return;
    button.__customTvReloadBound = true;
    button.addEventListener('click', function(event) {
      customTvDiagnosticErrorEvent(button.ownerDocument, button, event.isTrusted ? 'reload-click-manual' : 'reload-click-auto');
      try { CustomTvPlayback.onPlayerReload(); } catch (e) {}
    });
  }
  function notifyAudienceGate() {
    if (reportedAudienceGate) return;
    var docs = customTvDocs();
    for (var d = 0; d < docs.length; d++) {
      var gate = docs[d].querySelector && docs[d].querySelector(AUDIENCE_GATE);
      if (gate && visible(gate)) {
        reportedAudienceGate = true;
        try { CustomTvPlayback.onAudienceGate(); } catch (e) {}
        return;
      }
    }
  }
  function notifyPlayerError() {
    var button = playerErrorButton();
    if (!button || button.__customTvErrorReported) return;
    button.__customTvErrorReported = true;
    customTvDiagnosticErrorEvent(button.ownerDocument, button, 'shown');
    try { CustomTvPlayback.onPlayerError(); } catch (e) {}
  }
  function isOffline() {
    var docs = customTvDocs();
    for (var d = 0; d < docs.length; d++) {
      var doc = docs[d];
      if (!doc || !doc.querySelector) continue;
      if (visible(doc.querySelector(OFFLINE_EMBED))) return true;
      var overlay = doc.querySelector(
        '[data-a-target*="offline"], [class*="player-overlay-offline"], [class*="offline-overlay"]'
      );
      if (visible(overlay)) {
        return true;
      }
      var nodes = doc.querySelectorAll('h1, h2, h3, p, span, [data-a-target], [aria-label]');
      for (var i = 0; i < nodes.length; i++) {
        var t = ((nodes[i].getAttribute('aria-label') || '') + ' ' + (nodes[i].textContent || ''))
          .toLowerCase().replace(/\s+/g, ' ').trim();
        if (!t || t.length > 64) continue;
        if (isOfflineLabel(t) && visible(nodes[i])) return true;
      }
    }
    return false;
  }
  // Twitch says «не в сети» both of a channel and, as «Кажется, вы не в сети», of the viewer's lost connection.
  function isOfflineLabel(t) {
    if (/(^|[\s,.!])вы не в сети/.test(t)) return false;
    return t === 'offline' || t.indexOf('is offline') !== -1 || t.indexOf('не в сети') !== -1;
  }
  function notifyOffline() {
    if (recordingPage) return;
    var offline = isOffline();
    if (offline === reportedOffline) return;
    reportedOffline = offline;
    if (!offline) return;
    try { CustomTvPlayback.onOffline(); } catch (e) {}
  }

  return {
    OFFLINE_EMBED: OFFLINE_EMBED,
    AUDIENCE_GATE: AUDIENCE_GATE,
    recordingPage: recordingPage,
    clipPage: clipPage,
    isReportedOffline: function() { return reportedOffline; },
    armPlayerReload: armPlayerReload,
    notifyAudienceGate: notifyAudienceGate,
    notifyPlayerError: notifyPlayerError,
    notifyOffline: notifyOffline,
  };
})());
