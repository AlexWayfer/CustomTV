(function() {
  var pageState = customTvOverlayPageState;
  var chrome = customTvOverlayChrome;
  var playback = customTvOverlayPlayback;
  var OFFLINE_EMBED = pageState.OFFLINE_EMBED;
  var AUDIENCE_GATE = pageState.AUDIENCE_GATE;
  var recordingPage = pageState.recordingPage;
  var clipPage = pageState.clipPage;

  function disclosureText(el) {
    var label = el && (el.getAttribute('aria-label') || '');
    return (label + ' ' + ((el && el.textContent) || '')).toLowerCase();
  }
  function isDisclosure(el) {
    if (!el || !el.closest) return false;
    if (el.closest('.disclosure-tool')) return true;
    if (el.closest('[class*="disclosure-tool"]')) return true;
    var t = disclosureText(el);
    return t.indexOf('certain audiences') !== -1
      || t.indexOf('content classification') !== -1
      || t.indexOf('paid promotion') !== -1
      || t.indexOf('определённ') !== -1
      || t.indexOf('определенн') !== -1
      || t.indexOf('включает реклам') !== -1;
  }
  function isProtected(el) {
    if (!el || !el.closest) return true;
    if (isDisclosure(el)) return true;
    // The channel name in the offline heading links to Twitch, like the links we hide in live overlays.
    if (el.closest(OFFLINE_EMBED)) return true;
    if (el.closest('.player-controls')) return true;
    if (el.closest('[data-a-target="player-controls"]')) return true;
    if (el.closest('[data-a-target="player-twitch-logo-button"]')) return true;
    if (el.closest('.tw-modal-layer')) return true;
    if (el.tagName === 'VIDEO' || el.closest('video')) return true;
    if (el.querySelector && el.querySelector('video')) return true;
    var label = disclosureText(el);
    if (label.indexOf('skip') !== -1) return true;
    return false;
  }
  function isUnwantedCta(el) {
    if (isDisclosure(el)) return false;
    var label = disclosureText(el);
    if (label.indexOf('subscribe') !== -1) return true;
    if (label.indexOf('follow') !== -1) return true;
    if (label.indexOf('gift') !== -1) return true;
    if (label.indexOf('подари') !== -1) return true;
    if (label.indexOf('гифт') !== -1) return true;
    if (label.indexOf('подписк') !== -1) return true;
    if (label.indexOf('learn more') !== -1) return true;
    if (label.indexOf('подробнее') !== -1) return true;
    if (label.indexOf('узнать больше') !== -1) return true;
    var href = (el.getAttribute('href') || '').toLowerCase();
    if (el.tagName === 'A' && href.indexOf('twitch.tv') !== -1 && href.indexOf('player.twitch.tv') === -1) {
      return true;
    }
    return false;
  }
  function pinDisclosure(node) {
    if (!node || !node.style) return;
    node.style.setProperty('position', 'absolute', 'important');
    node.style.setProperty('top', 'var(--customtv-disclosure-top, 8px)', 'important');
    // Clears the app's top-right buttons or full screen stream info, or the 44px sleep timer button by default.
    node.style.setProperty('right', 'var(--customtv-disclosure-right, 52px)', 'important');
    node.style.setProperty('left', 'var(--customtv-disclosure-left, auto)', 'important');
    node.style.setProperty('bottom', 'auto', 'important');
    node.style.removeProperty('inset');
    node.style.setProperty('transform', 'translate(0, 0)', 'important');
    node.style.setProperty('margin', '0', 'important');
    node.style.setProperty('align-self', 'flex-start', 'important');
    node.style.setProperty('justify-self', 'var(--customtv-disclosure-justify, end)', 'important');
    node.style.setProperty('width', 'auto', 'important');
    // Also clears the minimize button or an overlaid chat on the left.
    node.style.setProperty('max-width', 'calc(100% - var(--customtv-disclosure-span, 104px))', 'important');
    node.style.setProperty('box-sizing', 'border-box', 'important');
    node.style.setProperty('overflow-wrap', 'anywhere', 'important');
    node.style.setProperty('word-break', 'break-word', 'important');
    applyDisclosureTextWrap(node);
  }
  function applyDisclosureTextWrap(root) {
    root.style.setProperty('white-space', 'normal', 'important');
    var nodes = root.querySelectorAll('a, button, h1, h2, h3, h4, p, span, div, li, figure, [role="button"]');
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      // The card's own width cap is in the stylesheet; an inline 100% here would override it.
      if (!el.style || el.classList.contains('tw-transition')) continue;
      var tag = String(el.tagName || '').toLowerCase();
      var interactive = tag === 'button' || tag === 'a' || !!(el.getAttribute && el.getAttribute('role') === 'button');
      if (!interactive && el.childNodes && el.childNodes.length === 1 && el.firstElementChild &&
          String(el.firstElementChild.tagName || '').toLowerCase() === 'svg') {
        el.style.setProperty('width', '14px', 'important');
        el.style.setProperty('height', '14px', 'important');
        el.style.setProperty('display', 'inline-flex', 'important');
        el.style.setProperty('align-items', 'center', 'important');
        continue;
      }
      el.style.setProperty('white-space', 'normal', 'important');
      el.style.setProperty('max-width', '100%', 'important');
      el.style.setProperty('overflow-wrap', 'anywhere', 'important');
      el.style.setProperty('word-break', 'break-word', 'important');
    }
  }
  function disclosureRoot(el) {
    if (!el || !el.closest) return el;
    return el.closest('.disclosure-tool')
      || el.closest('[class*="disclosure-tool"]')
      || el.closest('.dt-attach-top-right')
      || el;
  }
  function touchesAudienceGate(el) {
    return !!(el.closest(AUDIENCE_GATE) || el.querySelector(AUDIENCE_GATE));
  }
  function pinAudiencePlaques(doc, vw, vh) {
    var pinned = [];
    function add(el) {
      var root = disclosureRoot(el);
      if (!root || pinned.indexOf(root) !== -1) return;
      pinned.push(root);
      pinDisclosure(root);
    }
    var named = doc.querySelectorAll('.disclosure-tool, .dt-attach-top-right');
    for (var n = 0; n < named.length; n++) add(named[n]);
    if (pinned.length) return;
    var blocks = doc.querySelectorAll('button, div, aside, section');
    for (var i = 0; i < blocks.length; i++) {
      var el = blocks[i];
      var t = disclosureText(el);
      if (t.indexOf('certain audiences') === -1
        && t.indexOf('paid promotion') === -1
        && t.indexOf('определённ') === -1
        && t.indexOf('определенн') === -1
        && t.indexOf('включает реклам') === -1) {
        continue;
      }
      if (touchesAudienceGate(el)) continue;
      var node = el;
      for (var d = 0; d < 8 && node && node.parentElement; d++) {
        var parent = node.parentElement;
        if (parent === doc.body || parent === doc.documentElement) break;
        if (touchesAudienceGate(parent)) break;
        var pr = parent.getBoundingClientRect();
        if (pr.width > vw * 0.85 || pr.height > vh * 0.45) break;
        node = parent;
        if (String(node.className || '').indexOf('disclosure-tool') !== -1) break;
      }
      add(node);
      if (pinned.length) return;
    }
  }
  function hideNode(node) {
    if (!node || !node.style) return;
    node.style.setProperty('display', 'none', 'important');
    node.style.setProperty('pointer-events', 'none', 'important');
  }
  function hideOverlayFrom(el, vw, vh) {
    var node = el;
    var body = el.ownerDocument && el.ownerDocument.body;
    for (var d = 0; d < 10 && node && node !== body; d++) {
      if (!node || isProtected(node) || isDisclosure(node)) break;
      var nr = node.getBoundingClientRect();
      var topPlaque = nr.top >= 0 && nr.top < vh * 0.42 &&
        nr.height > 32 && nr.height < vh * 0.45 &&
        nr.width > 72 && nr.width < vw * 0.85;
      if (topPlaque) {
        hideNode(node);
        return;
      }
      node = node.parentElement;
    }
  }
  function hideTopChannelPlaques(doc, vw, vh) {
    var named = doc.querySelectorAll(
      '.top-bar, .stream-info-card, .stream-info-card__image, .stream-info-social-panel'
    );
    for (var n = 0; n < named.length; n++) {
      if (!isProtected(named[n]) && !isDisclosure(named[n])) hideNode(named[n]);
    }
    var overlay = doc.querySelector('.video-player__overlay');
    var first = overlay && overlay.firstElementChild;
    var controls = first &&
      first.querySelector('.player-controls, video, [data-a-target="player-controls"]');
    if (first && !isProtected(first) && !controls) {
      var skeleton = first.querySelector(':scope > .tw-transition');
      if (skeleton && !isProtected(skeleton)) hideNode(skeleton);
    }
    var seeds = doc.querySelectorAll('button, a, [role="button"], img');
    for (var i = 0; i < seeds.length; i++) {
      var el = seeds[i];
      if (isProtected(el) || isDisclosure(el)) continue;
      if (el.tagName === 'IMG') {
        var r = el.getBoundingClientRect();
        if (r.top > vh * 0.35 || r.height > 96) continue;
      } else if (!isUnwantedCta(el)) {
        continue;
      }
      hideOverlayFrom(el, vw, vh);
    }
  }
  // A recording's controls lie over the lower half of the video, and a tap on their empty room or their time labels
  // would reach neither the video nor a control: it neither shows nor hides them. Only the controls themselves take a
  // touch; the rest goes through to the video, where the app shows or hides them. Hidden controls take none.
  var RECORDING_CONTROLS_TOUCH_CSS = [
    '.player-controls { pointer-events: none !important; }',
    '.player-controls button, .player-controls a, .player-controls input, .player-controls [role="button"],',
    '.player-controls [role="slider"], .player-controls [data-a-target="player-seekbar"],',
    '.player-controls [data-a-target="player-settings-menu"], .player-controls [data-a-target="player-settings-menu"] *,',
    '.player-controls [role="menu"], .player-controls [role="menu"] *,',
    '.player-controls [role="dialog"], .player-controls [role="dialog"] * {',
    '  pointer-events: auto !important;',
    '}',
    '.video-player__inactive .player-controls, .video-player__inactive .player-controls * {',
    '  pointer-events: none !important;',
    '}',
    // Twitch keeps the chapter list above the time labels and the seek bar, which leaves a phone's player room for
    // two chapters: it reaches down over them to just above the buttons, where its own button closes it, and up to
    // near the top.
    '.chapter-select-button__chapters [role="dialog"] { margin-bottom: 4px !important; }',
    '.chapter-select-button__chapters [role="dialog"] > * { max-height: calc(100vh - 52px) !important; }',
    // Twitch's third-party muted-audio alert keeps a narrow desktop box above the seek bar and wraps to five tall lines
    // on a phone. Compacting its type and letting it span up to the right-side player buttons keeps it to a short strip.
    '*:has(> .muted-segments-alert__scroll-wrapper), .muted-segments-alert {',
    '  width: max-content !important;',
    '  max-width: calc(100vw - 140px) !important;',
    '  padding: 4px 8px !important;',
    '  border-radius: 8px !important;',
    '}',
    '.muted-segments-alert__scroll-wrapper, .muted-segments-alert__scroll-wrapper * {',
    '  font-size: 11px !important;',
    '  line-height: 14px !important;',
    '  max-width: 100% !important;',
    '  white-space: normal !important;',
    '}',
    '.muted-segments-alert__scroll-wrapper {',
    '  max-height: 46px !important;',
    '  padding: 0 !important;',
    '}',
  ].join('\n');
  function isMutedAudioText(text) {
    var t = (text || '').toLowerCase();
    return t.indexOf('третьей стороне') !== -1
      || t.indexOf('отключен звук') !== -1
      || t.indexOf('отключён звук') !== -1
      || t.indexOf('third party') !== -1
      || t.indexOf('audio for portions') !== -1;
  }
  function isControlsBarContainer(el) {
    return !!(el && el.querySelector && (
      el.querySelector('[data-a-target="player-seekbar"]') ||
      el.querySelector('.vod-seekbar-time-labels') ||
      el.querySelector('.player-controls__right-control-group') ||
      el.querySelector('.player-controls__left-control-group')
    ));
  }
  function compactMutedAudioAlerts(doc, vw) {
    if (!recordingPage || !doc || !doc.querySelector) return;
    var controls = doc.querySelector('.player-controls, [data-a-target="player-controls"]');
    if (!controls || !controls.querySelectorAll) return;
    var seeds = controls.querySelectorAll('[class*="muted-segments"]');
    if (!seeds.length) {
      var all = controls.querySelectorAll('div, p, span');
      var matched = [];
      for (var i = 0; i < all.length; i++) {
        var candidate = all[i];
        if (!isControlsBarContainer(candidate) && isMutedAudioText(candidate.textContent)) {
          matched.push(candidate);
        }
      }
      seeds = matched;
    }
    var styled = [];
    for (var s = 0; s < seeds.length; s++) {
      var card = seeds[s];
      for (var d = 0; d < 6 && card && card.parentElement && card.parentElement !== controls; d++) {
        var parent = card.parentElement;
        if (isControlsBarContainer(parent)) break;
        var pr = parent.getBoundingClientRect ? parent.getBoundingClientRect() : null;
        if (pr && pr.width > vw * 0.85) break;
        card = parent;
      }
      if (!card || !card.style || styled.indexOf(card) !== -1) continue;
      styled.push(card);
      var cr = card.getBoundingClientRect ? card.getBoundingClientRect() : null;
      var centered = !!(cr && cr.width > 0 && Math.abs(cr.left + cr.width / 2 - vw / 2) < 24);
      var left = cr && cr.left > 12 ? Math.round(cr.left) : 12;
      var maxWidth = Math.max(180, centered ? vw - 208 : vw - left - 104);
      card.style.setProperty('font-size', '11px', 'important');
      card.style.setProperty('line-height', '14px', 'important');
      card.style.setProperty('padding', '4px 8px', 'important');
      card.style.setProperty('border-radius', '8px', 'important');
      card.style.setProperty('width', 'max-content', 'important');
      card.style.setProperty('max-width', maxWidth + 'px', 'important');
      card.style.setProperty('box-sizing', 'border-box', 'important');
      var inner = card.querySelectorAll ? card.querySelectorAll('div, p, span') : [];
      for (var k = 0; k < inner.length; k++) {
        if (!inner[k].style) continue;
        inner[k].style.setProperty('font-size', '11px', 'important');
        inner[k].style.setProperty('line-height', '14px', 'important');
        inner[k].style.setProperty('padding', '0', 'important');
        inner[k].style.setProperty('max-width', '100%', 'important');
        inner[k].style.setProperty('white-space', 'normal', 'important');
      }
    }
  }
  function injectInto(doc) {
    // WebView's error page after a failed load has no document element to put the style in.
    if (!doc || !doc.documentElement) return;
    customTvRestorePlayerStyles(doc);
    customTvApplyDisclosureRoom(doc);
    var style = doc.getElementById('customtv-hide-top');
    var css = [
        'html, body, #root, .root { background: transparent !important; overflow: hidden !important; }',
        '#root .top-bar, #root .pl-controls-top, #root .player-streaminfo,',
        '#root .theatre-social-panel, #root .follow-panel-overlay,',
        '#root .stream-info-card, #root .stream-info-card__image, #root .stream-info-social-panel {',
        '  display: none !important; visibility: hidden !important;',
        '}',
        '#root .video-player__overlay > div:first-child > .tw-transition {',
        '  display: none !important; visibility: hidden !important;',
        '}',
        '[data-a-target="player-overlay-follow-button"] { display: none !important; }',
        '[data-a-target="player-overlay-subscribe-button"] { display: none !important; }',
        // The app's own button in the middle plays and pauses; Twitch's flash of the same icon there would sit under it.
        '.player-overlay-background button + .tw-transition { display: none !important; }',
        // The player plays at full volume (FULL_VOLUME_JS); the system volume sets the loudness.
        '.volume-slider__slider-container { display: none !important; }',
        recordingPage ? RECORDING_CONTROLS_TOUCH_CSS : '',
        // A clip turns its sound on as it starts (setUpClip), but Twitch's hint to tap for sound stays a few seconds.
        clipPage ? '.click-to-unmute__container { display: none !important; }' : '',
        // On a compact phone player the share card's title overlaps the close button in the top-right corner,
        // and the underlying seekbar in .player-controls sits over the copy button row.
        clipPage ? '.player-overlay-background--darkness-3 { z-index: 6 !important; }' : '',
        clipPage ? '.player-overlay-background--darkness-3 button[aria-label] { z-index: 2 !important; }' : '',
        clipPage
          ? '.video-player__default-player:has(.player-overlay-background--darkness-3 .copy-button) .player-controls,' +
            ' .video-player__default-player:has(.player-overlay-background--darkness-3 .copy-button) .player-controls *' +
            ' { display: none !important; pointer-events: none !important; }'
          : '',
        '[data-a-target*="overlay-gift"] { display: none !important; }',
        '[data-a-target="follow-button"] { display: none !important; }',
        '[data-a-target="subscribe-button"] { display: none !important; }',
        '[data-a-target*="learn-more"] { display: none !important; pointer-events: none !important; }',
        '[data-a-target*="learn_more"] { display: none !important; pointer-events: none !important; }',
        '[class*="learn-more"] { display: none !important; pointer-events: none !important; }',
        '[class*="LearnMore"] { display: none !important; pointer-events: none !important; }',
        '[aria-label*="Learn more" i] { display: none !important; pointer-events: none !important; }',
        '[aria-label*="Learn More"] { display: none !important; pointer-events: none !important; }',
        '.disclosure-tool, .dt-attach-top-right {',
        '  position: absolute !important;',
        '  top: var(--customtv-disclosure-top, 8px) !important;',
        '  right: var(--customtv-disclosure-right, 52px) !important;',
        '  left: var(--customtv-disclosure-left, auto) !important;',
        '  bottom: auto !important;',
        '  transform: translate(0, 0) !important;',
        '  margin: 0 !important;',
        '  align-self: flex-start !important;',
        '  width: auto !important;',
        '  max-width: calc(100% - var(--customtv-disclosure-span, 104px)) !important;',
        '  box-sizing: border-box !important;',
        '  font-size: 11px !important;',
        '  line-height: 14px !important;',
        '  overflow-wrap: anywhere !important;',
        '  transition: opacity 0.15s ease !important;',
        '}',
        '.disclosure-tool button, .dt-attach-top-right button {',
        '  min-height: 0 !important;',
        '  height: auto !important;',
        '  padding: 3px 8px !important;',
        '  border-radius: 12px !important;',
        '}',
        '.disclosure-tool div:has(> button:only-child),',
        '.dt-attach-top-right div:has(> button:only-child) {',
        '  padding: 0 !important;',
        '  border-radius: 12px !important;',
        '}',
        '.disclosure-tool .tw-transition > *:not(button):not(:has(button)),',
        '.dt-attach-top-right .tw-transition > *:not(button):not(:has(button)) {',
        '  min-height: 0 !important;',
        '  padding: 3px 8px !important;',
        '  border-radius: 12px !important;',
        '}',
        '.disclosure-tool div:has(ul, li) button,',
        '.dt-attach-top-right div:has(ul, li) button {',
        '  padding: 2px 4px !important;',
        '}',
        '.disclosure-tool svg, .dt-attach-top-right svg {',
        '  width: 14px !important;',
        '  height: 14px !important;',
        '}',
        '.video-player__inactive .disclosure-tool,',
        '.video-player__inactive .dt-attach-top-right {',
        '  opacity: 0 !important;',
        '  pointer-events: none !important;',
        '}',
        '@media (prefers-reduced-motion: reduce) {',
        '  .disclosure-tool, .dt-attach-top-right { transition: none !important; }',
        '}',
        // As the plaque hides, Twitch lays the fading card out absolutely in a root that has shrunk to
        // nothing at its right edge. Capped at that root's width and placed from its left, the card would
        // collapse and wrap its text word by word; it keeps its width and ends at that edge instead.
        '.disclosure-tool .tw-transition, .dt-attach-top-right .tw-transition {',
        '  left: var(--customtv-disclosure-card-left, auto) !important;',
        '  right: var(--customtv-disclosure-card-right, 0px) !important;',
        '  width: max-content !important;',
        '  max-width: calc(100vw - var(--customtv-disclosure-span, 104px)) !important;',
        '}',
        // Twitch's buffering hint keeps its desktop width of 20rem and grows up past the top of a phone's
        // player, taking its close button with it. It spans the width between the app's corner buttons
        // instead, so it takes fewer lines and stays clear of them.
        '*:has(> .low-latency-notification) {',
        '  right: 52px !important;',
        '  margin-right: 0 !important;',
        '}',
        '.low-latency-notification {',
        '  max-width: calc(100vw - 104px) !important;',
        '}',
        '.disclosure-tool *:not(svg):not(path):not(img),',
        '.dt-attach-top-right *:not(svg):not(path):not(img) {',
        '  font-size: 11px !important;',
        '  line-height: 14px !important;',
        '  max-width: 100% !important;',
        '  white-space: normal !important;',
        '  overflow-wrap: anywhere !important;',
        '  word-break: break-word !important;',
        '}'
    ].join('\n');
    if (!style) {
      style = doc.createElement('style');
      style.id = 'customtv-hide-top';
    }
    if (style.textContent !== css) style.textContent = css;
    var parent = doc.head || doc.documentElement;
    if (style.parentNode !== parent || style !== parent.lastElementChild) {
      parent.appendChild(style);
    }
    var vw = (doc.defaultView && doc.defaultView.innerWidth) || 0;
    var vh = (doc.defaultView && doc.defaultView.innerHeight) || 0;
    if (vh <= 0) return;
    pinAudiencePlaques(doc, vw, vh);
    hideTopChannelPlaques(doc, vw, vh);
    compactMutedAudioAlerts(doc, vw);
  }
  function observeDoc(doc) {
    if (!doc || !doc.documentElement || doc.documentElement.__customTvTopObs) return;
    doc.documentElement.__customTvTopObs = true;
    // Class changes show overlays too; style changes are left out because inject() writes them itself.
    var obs = new MutationObserver(schedule);
    obs.observe(doc.documentElement, {
      childList: true, subtree: true, attributes: true, attributeFilter: ['class'],
    });
  }
  function watchIframes(doc) {
    if (!doc || !doc.querySelectorAll) return;
    var iframes = doc.querySelectorAll('iframe');
    for (var i = 0; i < iframes.length; i++) {
      var iframe = iframes[i];
      if (iframe.__customTvLoad) continue;
      iframe.__customTvLoad = true;
      iframe.addEventListener('load', function() { schedule(); });
    }
  }
  var injecting = false;
  function inject() {
    if (injecting) return;
    injecting = true;
    try {
      var docs = customTvDocs();
      for (var i = 0; i < docs.length; i++) {
        injectInto(docs[i]);
        observeDoc(docs[i]);
        watchIframes(docs[i]);
      }
      pageState.armPlayerReload();
    } finally {
      injecting = false;
    }
  }
  var scheduled = false;
  function schedule() {
    if (scheduled) return;
    scheduled = true;
    requestAnimationFrame(function() {
      scheduled = false;
      inject();
      armAllPlayback();
    });
  }
  function armAllPlayback() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      playback.armPlaybackSync(docs[i]);
      chrome.armChromeSync(docs[i]);
      chrome.armScrollableTouch(docs[i]);
    }
  }
  inject();
  armAllPlayback();
  chrome.notifyControls();
  pageState.notifyOffline();
  pageState.armPlayerReload();
  pageState.notifyPlayerError();
  pageState.notifyAudienceGate();
  if (window.__customTvOverlayBooted) return;
  window.__customTvOverlayBooted = true;
  // The DOM observers and iframe loads schedule inject(); layout changes only on resize.
  window.addEventListener('resize', schedule);
  window.addEventListener('resize', chrome.notifyControlBar);
  window.addEventListener('resize', chrome.notifySeekbar);
  setInterval(function() {
    chrome.notifyControls();
    chrome.keepChapterListUp();
    pageState.notifyOffline();
    pageState.armPlayerReload();
    pageState.notifyPlayerError();
    pageState.notifyAudienceGate();
    var d = playback.playerDoc();
    if (d) customTvRestorePlayerStyles(d);
    if (d) customTvQualityTick(d);
    var v = d && d.querySelector('video');
    var adBreak = playback.isAdBreak(d);
    var handoff = d && d.defaultView && d.defaultView.__customTvAudioHandoff;
    if (handoff) handoff.tick(adBreak);
    var output = handoff && handoff.output();
    if (output) {
      playback.notifyLiveTick(d, output.media, false);
      if (playback.hasRenderedFrame(output.media, true)) playback.notifyPlayback(true);
      else if (output.player.isPaused()) playback.notifyPlayback(false);
      return;
    }
    if (v) customTvDiagnosticTick(d, v, !recordingPage && !adBreak);
    playback.notifyLiveTick(d, v, adBreak);
    if (adBreak) {
      playback.notifyPlaybackIfRendered(v);
      return;
    }
    if (v) {
      var w = d.defaultView;
      if (playback.hasRenderedFrame(v)) {
        var p = customTvPlayer(d);
        var twitchPaused = !!(p && p.isPaused && p.isPaused());
        var btn = d.querySelector('[data-a-target="player-play-pause-button"]');
        var buttonPaused = !!(btn && !btn.disabled && typeof customTvTwitchButtonState === 'function' &&
            customTvTwitchButtonState(btn) === 'paused');
        if (twitchPaused || buttonPaused) {
          if (!w || (!w.__customTvUserPaused && !w.__customTvRestartingLive)) {
            if (typeof customTvSyncTwitchPlaying === 'function') {
              customTvSyncTwitchPlaying(d, p);
            } else if (twitchPaused && p.play) {
              try { p.play(); } catch (e) {}
            }
            if (!twitchPaused) playback.notifyPlayback(true);
          } else if (twitchPaused) {
            playback.notifyPlayback(false);
          }
        } else {
          playback.notifyPlayback(true);
        }
      } else if ((w && w.__customTvRestartingLive) || playback.bufferingPause(d, v) ||
          !v.paused || !playback.pausedByViewer(d)) {
        playback.notifyBuffering(true);
      } else if (v.paused && playback.pausedByViewer(d)) {
        playback.notifyPlayback(false);
      }
    }
  }, 800);
})();
