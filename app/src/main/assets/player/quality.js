(function(mode) {
  // 'user' brings back the viewer's own quality; 'auto' lets the player choose; 'best' plays the highest one.
  // The viewer's own quality waits in localStorage while Twitch's own key stays on Auto, so a new page starts IVS in
  // Auto without resetting the stream on the first fullscreen or zoom switch.
  var KEY = CUSTOM_TV_USER_QUALITY_KEY;
  var v = document.querySelector('video');
  var diagnostic = customTvDiagnosticCommand(document, 'quality', mode);
  diagnostic(v, 'request');
  var flow = customTvQualityFlow(document);
  var p = customTvPlayer(document);
  if (!p || !p.getQualities) return;
  // Ensure the player shim is installed before reading the current mode.
  flow.videoPreference();
  var initializing = !flow.isInitialized();
  function setFixedQuality(quality, reassert) {
    flow.video({ auto: false, group: quality.group }, diagnostic, reassert);
  }
  function setAutomaticQuality() {
    flow.video({ auto: true, group: null }, diagnostic);
  }
  var current = p.getQuality();
  var soundOnly = flow.isAudioOnly() || !!current && current.group === 'audio_only';
  var auto = p.isAutoQualityMode ? p.isAutoQualityMode() : true;
  var saved = null;
  try { saved = JSON.parse(localStorage.getItem(KEY)); } catch (e) {}
  var twitchStoredGroup = customTvReadStoredGroup(localStorage);
  if (twitchStoredGroup) {
    customTvNormalizeTwitchQualityStorage(localStorage);
    if (!saved || saved.applied === 'user') {
      saved = { auto: false, group: twitchStoredGroup, applied: 'user' };
      try { localStorage.setItem(KEY, JSON.stringify(saved)); } catch (e) {}
    }
  }
  // A quality picked in the menu after the app let the player choose is the viewer's own now.
  if (saved && saved.applied === 'auto' && !auto && !soundOnly && !flow.isPending()) {
    saved = current && current.group ? { auto: false, group: current.group, applied: 'user' } : null;
    if (saved) localStorage.setItem(KEY, JSON.stringify(saved));
    else localStorage.removeItem(KEY);
  }
  if (mode === 'user') {
    flow.markInitialized();
    if (!saved) {
      if (!soundOnly && !auto) setAutomaticQuality();
      return;
    }
    if (saved.auto) {
      localStorage.removeItem(KEY);
      if (flow.isPending() || soundOnly || !auto) setAutomaticQuality();
      return;
    }
    saved = { auto: false, group: saved.group, applied: 'user' };
    localStorage.setItem(KEY, JSON.stringify(saved));
    customTvNormalizeTwitchQualityStorage(localStorage);
    var fixed = saved.group && p.getQualities().find(function(q) { return q.group === saved.group; });
    if (fixed) {
      if (initializing || flow.isPending() || soundOnly || auto || !current || current.group !== fixed.group) {
        setFixedQuality(fixed, initializing);
      }
    } else if (p.setAutoQualityMode) {
      setAutomaticQuality();
    }
    return;
  }
  if (!saved || saved.applied === 'user') {
    var preference = soundOnly || flow.isPending() ? flow.videoPreference() :
      (saved ? { auto: saved.auto, group: saved.group } : { auto: auto, group: current ? current.group : null });
    saved = { auto: preference.auto, group: preference.group, applied: mode };
  } else {
    saved.applied = mode;
  }
  localStorage.setItem(KEY, JSON.stringify(saved));
  customTvNormalizeTwitchQualityStorage(localStorage);
  if (mode === 'auto') {
    if (p.setAutoQualityMode) setAutomaticQuality();
    return;
  }
  var best = customTvTopVideoQuality(p.getQualities());
  if (best && (flow.isPending() || soundOnly || auto || !current || current.group !== best.group)) {
    setFixedQuality(best);
  }
})
