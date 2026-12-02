var customTvOverlayChrome = window.__customTvOverlayChrome || (window.__customTvOverlayChrome = (function() {
  var recordingPage = customTvOverlayPageState.recordingPage;
  var clipPage = customTvOverlayPageState.clipPage;
  // The chapter list closes with the controls, even while a finger scrolls it: while it is open, the controls stay.
  var CHAPTER_LIST = '.chapter-select-button__chapters [role="dialog"]';
  // The layer over the video that plays or pauses a recording on a click; buttons and notes sit apart.
  var VIDEO_CLICK_LAYER = '[data-a-target="player-overlay-click-handler"]';
  // A finger that holds the seek bar moves no pointer at all: while it holds, the controls stay.
  // Twitch's preview of the time and the frame follows only a pointer over the bar, while a finger's drag moves only
  // the thumb: the pointer comes over the bar with the finger, follows it, and leaves the bar as it lifts.
  var SEEKBAR = '[data-a-target="player-seekbar"]';

  function readControlsVisible() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      if (clipShareDialog(docs[i]) || playerModalDialog(docs[i])) return true;
      var root = docs[i].querySelector && docs[i].querySelector('.video-player__default-player');
      if (root) return root.classList.contains('video-player__inactive') === false;
    }
    return true;
  }
  // The share of the page under the top of the bottom-right control buttons, or on a recording
  // under its time labels, which sit over the seek bar above those buttons. A stream keeps the
  // buttons' top even when Twitch gives it a seek bar. Offsets ignore the transforms that slide
  // the bar while it shows or hides.
  function readControlBarFraction() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      var d = docs[i];
      if (!d.querySelector) continue;
      var labels = recordingPage && d.querySelector('.vod-seekbar-time-labels');
      var el = (labels && labels.offsetHeight ? labels : null)
        || d.querySelector('.player-controls__right-control-group')
        || d.querySelector('[data-a-target="player-controls"]');
      if (!el || !el.offsetHeight) continue;
      var top = 0;
      for (var node = el; node; node = node.offsetParent) top += node.offsetTop;
      var height = d.documentElement.clientHeight;
      if (!height) continue;
      return Math.max(0, Math.min(1, (height - top) / height));
    }
    return -1;
  }
  var reportedControlBar = null;
  function notifyControlBar() {
    var fraction = Math.round(readControlBarFraction() * 1000) / 1000;
    if (fraction < 0 || fraction === reportedControlBar) return;
    reportedControlBar = fraction;
    try { CustomTvControls.onControlBar(fraction); } catch (e) {}
  }
  function pageOffset(el) {
    var left = 0, top = 0;
    for (var node = el; node; node = node.offsetParent) {
      left += node.offsetLeft;
      top += node.offsetTop;
    }
    return { left: left, top: top };
  }
  // Where a recording's seek bar sits, as shares of the page: the bar's left and right edges, its top, and the top of
  // the area that takes its touches. Offsets ignore the transforms that slide the bar while it shows or hides.
  function readSeekbar() {
    if (!recordingPage || clipPage) return null;
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      var d = docs[i];
      if (!d.querySelector) continue;
      var area = d.querySelector('[data-a-target="player-seekbar"]');
      var bar = area && area.querySelector('.seekbar-bar');
      if (!bar || !bar.offsetWidth) continue;
      var width = d.documentElement.clientWidth;
      var height = d.documentElement.clientHeight;
      if (!width || !height) continue;
      var barAt = pageOffset(bar);
      return [
        barAt.left / width,
        (barAt.left + bar.offsetWidth) / width,
        barAt.top / height,
        pageOffset(area).top / height,
      ].map(function(share) { return Math.round(share * 1000) / 1000; });
    }
    return null;
  }
  var reportedSeekbar = null;
  function notifySeekbar() {
    var seekbar = readSeekbar();
    if (!seekbar || seekbar.join() === reportedSeekbar) return;
    reportedSeekbar = seekbar.join();
    try { CustomTvControls.onSeekbar(seekbar[0], seekbar[1], seekbar[2], seekbar[3]); } catch (e) {}
  }
  function clipShareDialog(doc) {
    if (!clipPage || !doc || !doc.querySelector) return null;
    var copy = doc.querySelector('.player-overlay-background--darkness-3 .copy-button');
    if (!copy || !copy.offsetHeight) return null;
    return copy.closest('.player-overlay-background--darkness-3');
  }
  function isClipShareTarget(target) {
    if (!clipPage || !target || !target.closest) return false;
    var dialog = target.closest('.player-overlay-background--darkness-3');
    return !!(dialog && dialog.querySelector('.copy-button'));
  }
  function playerModalDialog(doc) {
    if (!doc || !doc.querySelector) return null;
    var modal = doc.querySelector('.tw-modal-layer .tw-modal, .tw-modal-layer [role="dialog"]');
    return modal && modal.offsetHeight ? modal : null;
  }
  function isPlayerModalTarget(target) {
    return !!(target && target.closest && target.closest('.tw-modal-layer'));
  }
  // Twitch's settings menu rises over the bottom corner, where the app's chat buttons sit, and a recording's chapter
  // list over the seek bar, where the app draws the chat's heat. Clip share and modal dialogs (such as closed caption
  // settings) cover the player too.
  function readSettingsMenuOpen() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      var d = docs[i];
      if (!d.querySelector) continue;
      if (d.querySelector('[data-a-target="player-settings-menu"]')) return true;
      var chapters = d.querySelector(CHAPTER_LIST);
      if (chapters && chapters.offsetHeight) return true;
      if (clipShareDialog(d)) return true;
      if (playerModalDialog(d)) return true;
    }
    return false;
  }
  var reportedSettingsMenu = null;
  function notifySettingsMenu() {
    var open = readSettingsMenuOpen();
    if (open === reportedSettingsMenu) return;
    reportedSettingsMenu = open;
    try { CustomTvControls.onSettingsMenu(open); } catch (e) {}
    notifyControls();
  }
  var reportedControls = null;
  var suppressLoopControlsUntil = 0;
  var suppressQualityControlsUntil = 0;
  function onClipLoopRestart() {
    if (!clipPage || reportedControls !== false) return;
    suppressLoopControlsUntil = Date.now() + 1500;
  }
  function onQualityChange() {
    if (reportedControls !== false) return;
    suppressQualityControlsUntil = Date.now() + 1000;
  }
  function clearLoopControlsSuppression() {
    suppressLoopControlsUntil = 0;
    suppressQualityControlsUntil = 0;
  }
  function leavePlayer(doc) {
    var area = doc && doc.querySelector && doc.querySelector('[data-a-target="video-ref"]');
    if (!area) return;
    var r = area.getBoundingClientRect();
    var away = { clientX: r.right + 1, clientY: r.bottom + 1, relatedTarget: doc.body };
    try {
      area.dispatchEvent(new MouseEvent('mouseleave', away));
      area.dispatchEvent(new MouseEvent('mouseout', Object.assign({ bubbles: true }, away)));
    } catch (e) {}
  }
  function notifyControls() {
    notifyControlBar();
    notifySeekbar();
    notifySettingsMenu();
    var controls = readControlsVisible();
    var suppress = (clipPage && Date.now() < suppressLoopControlsUntil) || Date.now() < suppressQualityControlsUntil;
    if (controls && suppress && !readSettingsMenuOpen()) {
      var docs = customTvDocs();
      for (var i = 0; i < docs.length; i++) leavePlayer(docs[i]);
      return;
    }
    if (controls === reportedControls) return;
    reportedControls = controls;
    try { CustomTvControls.onControlsVisible(controls); } catch (e) {}
  }
  function armChromeSync(doc) {
    var root = doc && doc.querySelector && doc.querySelector('.video-player__default-player');
    if (!root || root.__customTvChromeObs) return;
    root.__customTvChromeObs = true;
    var obs = new MutationObserver(notifyControls);
    obs.observe(root, { attributes: true, attributeFilter: ['class'] });
    // The settings menu comes and goes as a modal dialog that Twitch puts at the end of the body, not under the player.
    // The chapter list stays in place and only opens or closes: a tap on the controls checks again once it has.
    if (doc.body && !doc.body.__customTvSettingsObs) {
      doc.body.__customTvSettingsObs = true;
      new MutationObserver(notifySettingsMenu).observe(doc.body, { childList: true, subtree: true });
      if (typeof doc.execCommand === 'function' && !doc.__customTvExecCopyPatched) {
      doc.__customTvExecCopyPatched = true;
      var originalExecCommand = doc.execCommand.bind(doc);
      doc.execCommand = function(command) {
        if (String(command).toLowerCase() === 'copy') {
          var dialog = clipShareDialog(doc);
          if (dialog) {
            var active = doc.activeElement;
            var text = (active && typeof active.value === 'string' && active.value) ||
              (dialog.querySelector('input[data-a-target="tw-input"], .copy-button__copy-input') || {}).value;
            if (text) {
              try { CustomTvControls.copyText(text); } catch (e) {}
              return true;
            }
          }
        }
        return originalExecCommand.apply(doc, arguments);
      };
    }
    doc.addEventListener('click', function(event) {
        if (!(event.target && event.target.closest && event.target.closest('.player-controls'))) return;
        setTimeout(notifySettingsMenu, 50);
        setTimeout(notifySettingsMenu, 300);
      }, true);
    }
    notifyControls();
  }
  function armClipShareCopy(doc) {
    if (!clipPage || !doc || doc.__customTvClipCopyBound) return;
    doc.__customTvClipCopyBound = true;
    var clipWindow = doc.defaultView;
    var clipboard = clipWindow && clipWindow.navigator && clipWindow.navigator.clipboard;
    if (clipboard && typeof clipboard.writeText === 'function' && !clipboard.__customTvPatched) {
      clipboard.__customTvPatched = true;
      var originalWriteText = clipboard.writeText.bind(clipboard);
      clipboard.writeText = function(text) {
        if (typeof text === 'string' && text) {
          try { CustomTvControls.copyText(text); } catch (e) {}
        }
        return originalWriteText(text).catch(function() {});
      };
    }
    if (typeof doc.execCommand === 'function' && !doc.__customTvExecCopyPatched) {
      doc.__customTvExecCopyPatched = true;
      var originalExecCommand = doc.execCommand.bind(doc);
      doc.execCommand = function(command) {
        if (String(command).toLowerCase() === 'copy') {
          var dialog = clipShareDialog(doc);
          if (dialog) {
            var active = doc.activeElement;
            var text = (active && typeof active.value === 'string' && active.value) ||
              (dialog.querySelector('input[data-a-target="tw-input"], .copy-button__copy-input') || {}).value;
            if (text) {
              try { CustomTvControls.copyText(text); } catch (e) {}
              return true;
            }
          }
        }
        return originalExecCommand.apply(doc, arguments);
      };
    }
    doc.addEventListener('click', function(event) {
      var copyBtn = event.target && event.target.closest && event.target.closest('.copy-button');
      if (!copyBtn) return;
      var dialog = copyBtn.closest('.player-overlay-background--darkness-3') || doc;
      var input = dialog.querySelector('input[data-a-target="tw-input"], input[readonly], input[type="text"]');
      var text = input && input.value;
      if (text) {
        try { CustomTvControls.copyText(text); } catch (e) {}
      }
    }, true);
  }
  function isBareVideoClick(target) {
    if (!target || !target.closest || !target.closest(VIDEO_CLICK_LAYER)) return false;
    var control = target.closest(
      '[data-a-target="player-controls"], [data-a-target="content-classification-gate-overlay"], ' +
      '.disclosure-tool, [class*="disclosure-tool"], .dt-attach-top-right, ' +
      'button, a, input, [role="button"]'
    );
    return !control || control.matches(VIDEO_CLICK_LAYER);
  }
  function armScrollableTouch(doc) {
    if (!doc || !doc.documentElement || doc.documentElement.__customTvTouchBound) return;
    doc.documentElement.__customTvTouchBound = true;
    armClipShareCopy(doc);
    // A touch that began on a note, such as the audience plaque as it closes, can lift over the video once the note
    // has gone; its click would play or pause a recording, so the page drops it. On recordings and clips, bare video
    // clicks are dropped regardless of whether the native touchstart IPC arrived before lift.
    var touchStartedOnVideo = true;
    ['mousedown', 'mouseup', 'click'].forEach(function(type) {
      doc.addEventListener(type, function(event) {
        if (recordingPage) {
          if (!isBareVideoClick(event.target)) return;
        } else {
          if (touchStartedOnVideo) return;
          if (!(event.target && event.target.closest && event.target.closest(VIDEO_CLICK_LAYER))) return;
        }
        event.stopPropagation();
        event.preventDefault();
      }, true);
    });
    doc.addEventListener('touchstart', function(event) {
      clearLoopControlsSuppression();
      var node = event.target;
      var scrollable = false;
      while (node && node !== doc.documentElement) {
        if (node.nodeType === 1) {
          if (node.matches('[data-a-target="player-settings-menu"], [class*="settings-menu"], .tw-modal-layer')) {
            scrollable = true;
            break;
          }
          var style = doc.defaultView.getComputedStyle(node);
          if (node.scrollHeight > node.clientHeight + 1 &&
              (style.overflowY === 'auto' || style.overflowY === 'scroll')) {
            scrollable = true;
            break;
          }
        }
        node = node.parentElement;
      }
      var controls = !!(event.target && event.target.closest &&
        (event.target.closest('[data-a-target="player-controls"]') ||
          isClipShareTarget(event.target) ||
          isPlayerModalTarget(event.target)));
      var video = !!(event.target && event.target.closest && event.target.closest(VIDEO_CLICK_LAYER));
      touchStartedOnVideo = video;
      var disclosure = !!(event.target && event.target.closest &&
        event.target.closest('.disclosure-tool, [class*="disclosure-tool"]'));
      try { CustomTvControls.onTouchStart(scrollable, controls, video, disclosure); } catch (e) {}
    }, { capture: true, passive: true });
    armSeekbarHold(doc);
  }
  // Twitch hides its controls five seconds after they showed, and a pointer move does not put that off while they
  // show. Having the pointer leave the player and enter it again does: the enter starts Twitch's five seconds anew,
  // and React applies the leave and the enter together, so the controls never hide in between.
  function reenterPlayer(doc) {
    var area = doc.querySelector('[data-a-target="video-ref"]');
    if (!area) return false;
    try {
      area.dispatchEvent(new MouseEvent('mouseleave', { relatedTarget: doc.body }));
      area.dispatchEvent(new MouseEvent('mouseenter', { relatedTarget: doc.body }));
    } catch (e) {}
    return true;
  }
  function keepChapterListUp() {
    var docs = customTvDocs();
    for (var i = 0; i < docs.length; i++) {
      var list = docs[i].querySelector && docs[i].querySelector(CHAPTER_LIST);
      if (list && list.offsetHeight) reenterPlayer(docs[i]);
    }
  }
  function armSeekbarHold(doc) {
    var bar = null;
    var timer = null;
    function point(type, touch) {
      var r = bar.getBoundingClientRect();
      try {
        bar.dispatchEvent(new MouseEvent(type, {
          bubbles: true, relatedTarget: type === 'mousemove' ? null : doc.body,
          clientX: touch.clientX, clientY: r.top + r.height / 2,
        }));
      } catch (e) {}
    }
    function stop(touch) {
      if (timer) clearInterval(timer);
      timer = null;
      if (bar && bar.isConnected && touch) point('mouseout', touch);
      bar = null;
    }
    function reenter() {
      if (!bar || !bar.isConnected || !reenterPlayer(doc)) stop();
    }
    doc.addEventListener('touchstart', function(event) {
      var held = event.target && event.target.closest && event.target.closest(SEEKBAR);
      var touch = event.touches && event.touches[0];
      if (!held || !touch) return;
      stop();
      bar = held;
      point('mouseover', touch);
      point('mousemove', touch);
      timer = setInterval(reenter, 1000);
    }, { capture: true, passive: true });
    doc.addEventListener('touchmove', function(event) {
      var touch = event.touches && event.touches[0];
      if (bar && bar.isConnected && touch) point('mousemove', touch);
    }, { capture: true, passive: true });
    ['touchend', 'touchcancel'].forEach(function(type) {
      doc.addEventListener(type, function(event) {
        if (!event.touches || !event.touches.length) stop(event.changedTouches && event.changedTouches[0]);
      }, { capture: true, passive: true });
    });
  }

  return {
    notifyControlBar: notifyControlBar,
    notifySeekbar: notifySeekbar,
    notifyControls: notifyControls,
    armChromeSync: armChromeSync,
    armScrollableTouch: armScrollableTouch,
    keepChapterListUp: keepChapterListUp,
    onClipLoopRestart: onClipLoopRestart,
    onQualityChange: onQualityChange,
  };
})());
