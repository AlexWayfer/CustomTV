// Track requested modes separately from the state currently reported by the SDK.
var CUSTOM_TV_QUALITY_TRANSITION_TIMEOUT_MS = 10000;
var CUSTOM_TV_USER_QUALITY_KEY = 'customtv-user-quality';
var CUSTOM_TV_TWITCH_QUALITY_KEYS = ['video-quality', 'quality-bitrate', 'video-quality-highest-available'];

var customTvTopVideoQuality = function(qualities) {
    return (qualities || [])
        .filter(function(q) { return q && q.group && q.group !== 'audio_only'; })
        .slice()
        .sort(function(a, b) {
            return (b.height || 0) - (a.height || 0) ||
                (b.framerate || 0) - (a.framerate || 0) ||
                (b.bitrate || 0) - (a.bitrate || 0);
        })[0] || null;
};

var customTvReadStoredGroup = function(storage) {
    if (!storage) return null;
    try {
        var raw = storage.getItem('video-quality');
        if (!raw) return null;
        try {
            var parsed = JSON.parse(raw);
            if (parsed && typeof parsed.default === 'string') raw = parsed.default;
        } catch (e) {}
        return typeof raw === 'string' && raw && raw !== 'auto' && raw !== 'audio_only' ? raw : null;
    } catch (e) {
        return null;
    }
};

// Keep Twitch's own storage on Auto so the next page boots IVS in Auto without a manual-to-Auto reset.
var customTvNormalizeTwitchQualityStorage = function(storage) {
    if (!storage) return;
    try {
        storage.setItem('video-quality', '{"default":"auto"}');
        for (var i = 1; i < CUSTOM_TV_TWITCH_QUALITY_KEYS.length; i++) {
            storage.removeItem(CUSTOM_TV_TWITCH_QUALITY_KEYS[i]);
        }
    } catch (e) {}
};

var customTvQualityMatches = function(target, actual) {
    if (!actual || !actual.group) return false;
    if (target.group === 'audio_only') return actual.group === 'audio_only';
    if (actual.group === 'audio_only') return false;
    if (target.auto) return actual.auto;
    return target.group === actual.group && !actual.auto;
};

var customTvQualitySame = function(a, b) {
    return !!a && !!b && a.auto === b.auto && (a.auto || a.group === b.group);
};

// Leaving Auto must also cancel an ABR upgrade still queued for the currently reported rendition.
var customTvQualityAdaptive = function(currentGroup, nextGroup, automatic) {
    return !automatic && !!currentGroup && !!nextGroup && currentGroup !== 'audio_only' && nextGroup !== 'audio_only';
};

var customTvQualityHasPicture = function(width, height, audioOnly) {
    return width > 0 && height > 0 || audioOnly;
};

var customTvQualityResolve = function(target, qualities, canAuto) {
    if (!target.auto && qualities.some(function(q) { return q.group === target.group; })) return target;
    if (target.group === 'audio_only') return null;
    var video = customTvTopVideoQuality(qualities);
    if (!video) return null;
    return canAuto ? { auto: true, group: null } : { auto: false, group: video.group };
};

var customTvQualityFlow = function(doc) {
    var owner = doc.defaultView || window;
    if (owner.__customTvQualityFlow) return owner.__customTvQualityFlow;
    var player = null;
    var raw = null;
    var pending = null;
    var desired = null;
    var videoTarget = null;
    var uiCapGroup = null;
    var audioOnly = false;
    var busy = false;
    var applyingInternal = false;
    var emittingUiQuality = false;
    var modeInitialized = false;
    var lastViewport = null;
    var viewportFloor = null;
    var inQualityOptionClick = false;
    var rampCeilingGroup = null;
    var rampTimer = null;

    function now() {
        return typeof performance !== 'undefined' ? performance.now() : Date.now();
    }
    if (doc && doc.addEventListener) {
        doc.addEventListener('click', function(e) {
            var el = e && e.target;
            if (el && el.closest && el.closest('[data-a-target="player-settings-submenu-quality-option"]')) {
                inQualityOptionClick = true;
                if (typeof setTimeout === 'function') {
                    setTimeout(function() { inQualityOptionClick = false; }, 0);
                }
            }
        }, true);
    }
    function isSettingsMenuAction() {
        return inQualityOptionClick;
    }
    function suppressControlsWakeUp() {
        if (isSettingsMenuAction()) return;
        var chrome = owner && owner.customTvOverlayChrome;
        if (chrome && typeof chrome.onQualityChange === 'function') chrome.onQualityChange();
    }
    function notifyUiQualityChanged() {
        if (emittingUiQuality || !raw || !raw.emitQualityChanged) return;
        suppressControlsWakeUp();
        emittingUiQuality = true;
        try {
            raw.emitQualityChanged();
        } catch (e) {
        } finally {
            emittingUiQuality = false;
        }
    }
    function pageStorage() {
        try { return owner.localStorage || (typeof localStorage !== 'undefined' ? localStorage : null); } catch (e) { return null; }
    }
    function rawSnapshot() {
        var quality = raw && raw.getQuality();
        return {
            group: quality ? quality.group : null,
            auto: raw && raw.isAuto ? raw.isAuto() : false
        };
    }
    function snapshot() {
        var actual = rawSnapshot();
        if (actual.group === 'audio_only') return { group: 'audio_only', auto: false };
        if (raw && raw.canCapAuto && actual.auto) {
            if (uiCapGroup) return { group: uiCapGroup, auto: false };
            return { group: actual.group || (raw.topVideo() && raw.topVideo().group) || null, auto: true };
        }
        return actual;
    }
    function log(request, event) {
        if (request && request.diagnostic) request.diagnostic(doc.querySelector('video'), event);
    }
    function readSavedPreference() {
        var storage = pageStorage();
        if (!storage) return null;
        try {
            return JSON.parse(storage.getItem(CUSTOM_TV_USER_QUALITY_KEY));
        } catch (e) {
            return null;
        }
    }
    function saveViewerChoice(choice) {
        videoTarget = choice;
        var storage = pageStorage();
        if (!storage) return;
        customTvNormalizeTwitchQualityStorage(storage);
        try {
            if (choice.auto) storage.removeItem(CUSTOM_TV_USER_QUALITY_KEY);
            else storage.setItem(CUSTOM_TV_USER_QUALITY_KEY, JSON.stringify({ auto: false, group: choice.group, applied: 'user' }));
        } catch (e) {}
        // Twitch's React menu handler writes localStorage['video-quality'] right after setQuality returns.
        if (typeof setTimeout === 'function') {
            setTimeout(function() { customTvNormalizeTwitchQualityStorage(storage); }, 0);
        }
    }
    function syncViewport(floor) {
        viewportFloor = floor && (floor.width || floor.height) ?
            { width: floor.width || 1920, height: floor.height || 1080 } : null;
        if (!raw || !raw.setViewport) return;
        var baseW = lastViewport ? lastViewport.width : 0;
        var baseH = lastViewport ? lastViewport.height : 0;
        if (baseW <= 0 || baseH <= 0) {
            var v = doc.querySelector('video');
            var dpr = owner.devicePixelRatio || 1;
            if (v && v.clientWidth > 0 && v.clientHeight > 0) {
                baseW = Math.round(v.clientWidth * dpr);
                baseH = Math.round(v.clientHeight * dpr);
            } else if (viewportFloor) {
                baseW = viewportFloor.width;
                baseH = viewportFloor.height;
            }
        }
        if (baseW > 0 && baseH > 0) {
            raw.setViewport(
                viewportFloor ? Math.max(baseW, viewportFloor.width) : baseW,
                viewportFloor ? Math.max(baseH, viewportFloor.height) : baseH
            );
        }
    }
    function clearRamp() {
        rampCeilingGroup = null;
        if (rampTimer !== null && typeof clearTimeout === 'function') {
            clearTimeout(rampTimer);
        }
        rampTimer = null;
    }
    function bufferedAhead() {
        var v = doc && doc.querySelector && doc.querySelector('video');
        if (!v || !v.buffered || !isFinite(v.currentTime) || v.currentTime <= 0) return Infinity;
        var t = v.currentTime;
        var ahead = 0;
        try {
            for (var i = 0; i < v.buffered.length; i++) {
                var start = v.buffered.start(i);
                var end = v.buffered.end(i);
                if (start <= t + 0.5 && end > t) ahead = Math.max(ahead, end - t);
            }
        } catch (e) {
            return Infinity;
        }
        return ahead;
    }
    function sortedVideoQualities() {
        if (!player || !player.getQualities) return [];
        return (player.getQualities() || [])
            .filter(function(q) { return q && q.group && q.group !== 'audio_only'; })
            .slice()
            .sort(function(a, b) {
                return (b.height || 0) - (a.height || 0) ||
                    (b.framerate || 0) - (a.framerate || 0) ||
                    (b.bitrate || 0) - (a.bitrate || 0);
            });
    }
    function scheduleRampFallback() {
        if (rampTimer !== null && typeof clearTimeout === 'function') clearTimeout(rampTimer);
        rampTimer = typeof setTimeout === 'function' ? setTimeout(function() {
            rampTimer = null;
            advanceRamp(true);
        }, 2500) : null;
    }
    function setCappedCeiling(ceiling) {
        clearRamp();
        if (!ceiling || !raw || !raw.setMax) return;
        var list = sortedVideoQualities();
        var actual = raw.getQuality && raw.getQuality();
        var curIdx = actual ? list.findIndex(function(q) { return q.group === actual.group; }) : -1;
        var capIdx = list.findIndex(function(q) { return q.group === ceiling.group; });
        // With < 3s of forward buffer, jumping two or more rungs at once (e.g. 480p30 -> 1080p60 at 8 Mbps)
        // can empty the buffer before the larger segment arrives. Step one rung at a time first.
        if (curIdx >= 0 && capIdx >= 0 && curIdx - capIdx >= 2 && bufferedAhead() < 3) {
            rampCeilingGroup = ceiling.group;
            raw.setMax(list[curIdx - 1]);
            scheduleRampFallback();
            return;
        }
        raw.setMax(ceiling);
    }
    function advanceRamp(fromTimeout) {
        if (!rampCeilingGroup || audioOnly || !raw || !raw.canCapAuto) {
            clearRamp();
            return;
        }
        var list = sortedVideoQualities();
        var targetIdx = list.findIndex(function(q) { return q.group === rampCeilingGroup; });
        if (targetIdx < 0) {
            clearRamp();
            return;
        }
        var actual = raw.getQuality && raw.getQuality();
        var curIdx = actual ? list.findIndex(function(q) { return q.group === actual.group; }) : -1;
        applyingInternal = true;
        try {
            if (fromTimeout || curIdx < 0 || curIdx - targetIdx <= 1) {
                var finalCeiling = list[targetIdx];
                clearRamp();
                raw.setMax(finalCeiling);
            } else {
                raw.setMax(list[curIdx - 1]);
                scheduleRampFallback();
            }
        } finally {
            applyingInternal = false;
        }
    }
    function installPlayerShim(next) {
        var sdk = next.playerInstance || next;
        var core = sdk && sdk.core;
        var origGetQuality = next.getQuality ? next.getQuality.bind(next) : function() { return null; };
        var origIsAuto = next.isAutoQualityMode ? next.isAutoQualityMode.bind(next) : function() { return false; };
        var origSetQuality = next.setQuality ? next.setQuality.bind(next) : null;
        var origSetAuto = next.setAutoQualityMode ? next.setAutoQualityMode.bind(next) : null;
        var origSetMax = sdk && typeof sdk.setAutoMaxQuality === 'function' ? sdk.setAutoMaxQuality.bind(sdk) :
            (typeof next.setAutoMaxQuality === 'function' ? next.setAutoMaxQuality.bind(next) : null);
        var origSetInitialBitrate = sdk && typeof sdk.setAutoInitialBitrate === 'function' ?
            sdk.setAutoInitialBitrate.bind(sdk) : null;
        var viewportTarget = core && typeof core.setAutoViewportSize === 'function' ? core :
            (sdk && typeof sdk.setAutoViewportSize === 'function' ? sdk : null);
        var setViewport = null;

        if (viewportTarget) {
            if (!viewportTarget.__customTvNativeSetViewport) {
                var nativeSetViewport = viewportTarget.setAutoViewportSize.bind(viewportTarget);
                viewportTarget.__customTvNativeSetViewport = nativeSetViewport;
                viewportTarget.setAutoViewportSize = function(width, height) {
                    if (!viewportTarget.__customTvForwardingViewport && width > 0 && height > 0) {
                        lastViewport = { width: width, height: height };
                    }
                    var w = viewportFloor ? Math.max(width || 0, viewportFloor.width) : width;
                    var h = viewportFloor ? Math.max(height || 0, viewportFloor.height) : height;
                    return nativeSetViewport(w, h);
                };
            }
            setViewport = function(width, height) {
                viewportTarget.__customTvForwardingViewport = true;
                try {
                    return viewportTarget.setAutoViewportSize(width, height);
                } finally {
                    viewportTarget.__customTvForwardingViewport = false;
                }
            };
        }

        var extraQualityListeners = [];
        if (typeof next.addEventListener === 'function' && !next.__customTvListenersWrapped) {
            next.__customTvListenersWrapped = true;
            var origAddListener = next.addEventListener.bind(next);
            var origRemoveListener = next.removeEventListener ? next.removeEventListener.bind(next) : null;
            next.addEventListener = function(name, fn) {
                if (name === 'PlayerQualityChanged' && typeof fn === 'function' &&
                    extraQualityListeners.indexOf(fn) === -1) {
                    extraQualityListeners.push(fn);
                }
                return origAddListener(name, fn);
            };
            if (origRemoveListener) {
                next.removeEventListener = function(name, fn) {
                    if (name === 'PlayerQualityChanged') {
                        var idx = extraQualityListeners.indexOf(fn);
                        if (idx !== -1) extraQualityListeners.splice(idx, 1);
                    }
                    return origRemoveListener(name, fn);
                };
            }
        }

        var handle = {
            canCapAuto: !!(origSetMax && origSetAuto),
            getQuality: function() { return sdk && sdk.getQuality ? sdk.getQuality() : origGetQuality(); },
            isAuto: function() { return sdk && sdk.isAutoQualityMode ? sdk.isAutoQualityMode() : origIsAuto(); },
            setQuality: origSetQuality,
            setAuto: origSetAuto,
            setMax: origSetMax,
            setInitialBitrate: origSetInitialBitrate,
            setViewport: setViewport,
            topVideo: function() { return customTvTopVideoQuality(next.getQualities && next.getQualities()); },
            emitQualityChanged: function() {
                var currentSdk = next.playerInstance || next;
                var currentCore = currentSdk && currentSdk.core;
                var emitter = currentCore && currentCore.emitter;
                var q = next.getQuality ? next.getQuality() : null;
                if (emitter && typeof emitter.emit === 'function') {
                    emitter.emit('PlayerQualityChanged', q);
                    return;
                }
                var copy = extraQualityListeners.slice();
                for (var i = 0; i < copy.length; i++) {
                    try { copy[i](q); } catch (e) {}
                }
            }
        };

        next.__customTvActualQuality = handle.getQuality;
        if (handle.canCapAuto && !next.__customTvQualityWrapped) {
            next.__customTvQualityWrapped = true;
            next.isAutoQualityMode = function() {
                var actual = handle.getQuality();
                if (actual && actual.group === 'audio_only') return false;
                return uiCapGroup ? false : handle.isAuto();
            };
            next.getQuality = function() {
                var actual = handle.getQuality();
                if (actual && actual.group === 'audio_only') return actual;
                if (uiCapGroup && next.getQualities) {
                    var capped = next.getQualities().find(function(q) { return q.group === uiCapGroup; });
                    if (capped) return capped;
                }
                return actual;
            };
            next.setQuality = function(quality, adaptive) {
                if (!applyingInternal && quality && quality.group && quality.group !== 'audio_only') {
                    if (isSettingsMenuAction() || !readSavedPreference()) {
                        saveViewerChoice({ auto: false, group: quality.group });
                    }
                    if (!audioOnly) {
                        pending = null;
                        desired = null;
                        uiCapGroup = quality.group;
                        syncViewport(quality);
                        applyingInternal = true;
                        try {
                            if (!handle.isAuto()) handle.setAuto(true);
                            setCappedCeiling(quality);
                        } finally {
                            applyingInternal = false;
                        }
                        notifyUiQualityChanged();
                    }
                    return;
                }
                return origSetQuality.call(next, quality, adaptive);
            };
            next.setAutoQualityMode = function(value) {
                if (!applyingInternal && value) {
                    if (isSettingsMenuAction()) {
                        saveViewerChoice({ auto: true, group: null });
                        if (!audioOnly) {
                            pending = null;
                            desired = null;
                            uiCapGroup = null;
                            syncViewport(null);
                            var top = handle.topVideo();
                            applyingInternal = true;
                            try {
                                if (!handle.isAuto()) handle.setAuto(true);
                                if (top) setCappedCeiling(top);
                            } finally {
                                applyingInternal = false;
                            }
                            notifyUiQualityChanged();
                        }
                        return;
                    }
                    // Twitch calls setAutoQualityMode(true) on startup and on live pause/play or error reloads after
                    // reading {"default":"auto"}. Keep the active ceiling instead of treating it as a manual menu click.
                    if (audioOnly) {
                        submit({ auto: false, group: 'audio_only' });
                        return;
                    }
                    var saved = readSavedPreference();
                    var activeTarget = videoTarget ||
                        (saved && !saved.auto && saved.group ? { auto: false, group: saved.group } : null);
                    applyingInternal = true;
                    try {
                        origSetAuto.call(next, true);
                        if (activeTarget && !activeTarget.auto && activeTarget.group) {
                            uiCapGroup = activeTarget.group;
                            var activeCap = next.getQualities && next.getQualities().find(function(q) {
                                return q.group === activeTarget.group;
                            });
                            if (activeCap) {
                                syncViewport(activeCap);
                                setCappedCeiling(activeCap);
                            } else if (!pending && !desired) {
                                desired = { target: { auto: false, group: activeTarget.group }, reassert: true };
                            }
                        } else {
                            uiCapGroup = null;
                            syncViewport(null);
                            var topAuto = handle.topVideo();
                            if (topAuto) setCappedCeiling(topAuto);
                        }
                    } finally {
                        applyingInternal = false;
                    }
                    notifyUiQualityChanged();
                    return;
                }
                return origSetAuto.call(next, value);
            };
        }
        return handle;
    }
    function connect() {
        var next = customTvPlayer(doc);
        if (!next) return null;
        if (next === player) return player;
        clearRamp();
        if (player && player.removeEventListener) {
            player.removeEventListener('PlayerQualityChanged', onSdkQualityChanged);
            player.removeEventListener('PlayerQualitiesChanged', onQualitiesChanged);
            player.removeEventListener('PlayerError', failed);
        }
        player = next;
        raw = next.__customTvRawHandle || (next.__customTvRawHandle = installPlayerShim(next));
        // A replacement player cannot complete an operation issued to the old one.
        pending = null;
        if (player.addEventListener) {
            player.addEventListener('PlayerQualityChanged', onSdkQualityChanged);
            player.addEventListener('PlayerQualitiesChanged', onQualitiesChanged);
            player.addEventListener('PlayerError', failed);
        }
        if (!modeInitialized && !audioOnly && !pending && !desired && raw.canCapAuto) {
            var saved = readSavedPreference();
            var storedGroup = customTvReadStoredGroup(pageStorage());
            if (storedGroup) {
                customTvNormalizeTwitchQualityStorage(pageStorage());
                if (!saved || saved.applied === 'user') {
                    saved = { auto: false, group: storedGroup, applied: 'user' };
                    try { pageStorage().setItem(CUSTOM_TV_USER_QUALITY_KEY, JSON.stringify(saved)); } catch (e) {}
                }
            }
            if (saved && !saved.auto && saved.group && (!saved.applied || saved.applied === 'user')) {
                videoTarget = { auto: false, group: saved.group };
                desired = { target: videoTarget };
            }
        }
        return player;
    }
    function onSdkQualityChanged() {
        if (emittingUiQuality || applyingInternal) return;
        suppressControlsWakeUp();
        advanceRamp(false);
        tick();
    }
    function onQualitiesChanged() {
        tick();
        if (busy || audioOnly || pending || desired || !raw || !raw.canCapAuto || !player || !player.getQualities) return;
        var capGroup = rampCeilingGroup || uiCapGroup;
        if (capGroup) {
            var cap = player.getQualities().find(function(q) { return q.group === capGroup; });
            if (cap) {
                applyingInternal = true;
                try {
                    if (!raw.isAuto()) raw.setAuto(true);
                    if (uiCapGroup) syncViewport(cap);
                    setCappedCeiling(cap);
                } finally {
                    applyingInternal = false;
                }
                notifyUiQualityChanged();
            }
        }
    }
    function confirmed(actual) {
        if (!pending || !customTvQualityMatches(pending.target, actual)) return;
        var completed = pending;
        pending = null;
        log(completed, 'confirmed');
        if (desired && customTvQualityMatches(desired.target, actual)) {
            if (desired !== completed) log(desired, 'confirmed');
            desired = null;
        }
    }
    function failed() {
        var previous = pending;
        pending = null;
        log(previous, 'failed');
        // Do not retry a failed target indefinitely; a newer request can still restore the requested mode.
        if (previous && desired && customTvQualitySame(previous.target, desired.target)) desired = null;
        if (!busy) tick();
    }
    function tick() {
        if (busy) return;
        if (!pending && !desired) {
            try { connect(); } catch (e) {}
            if (!pending && !desired) return;
        }
        busy = true;
        try {
            if (!connect() || !player.getQualities) return;
            var actual = snapshot();
            confirmed(actual);
            if (pending && now() - pending.startedAt >= CUSTOM_TV_QUALITY_TRANSITION_TIMEOUT_MS) {
                var expired = pending;
                pending = null;
                log(expired, 'timeout');
                if (desired && customTvQualitySame(expired.target, desired.target)) desired = null;
                else if (desired) desired.force = true;
            }
            if (pending || !desired) return;
            if (!desired.force && !desired.reassert && customTvQualityMatches(desired.target, actual)) {
                log(desired, 'confirmed');
                desired = null;
                return;
            }
            var request = desired;
            var qualities = player.getQualities() || [];
            var target = customTvQualityResolve(request.target, qualities, !!(raw && raw.setAuto));
            if (!target) return;
            request.target = target;
            var fixed = !target.auto && qualities.find(function(q) { return q.group === target.group; });
            pending = request;
            pending.startedAt = now();
            var event = target.auto ? 'auto' : 'fixed';
            log(request, event + '-before');
            applyingInternal = true;
            try {
                if (target.group === 'audio_only') {
                    clearRamp();
                    raw.setQuality(fixed, false);
                } else if (raw.canCapAuto) {
                    var sdkNow = rawSnapshot();
                    var ceiling = target.auto ? raw.topVideo() : fixed;
                    uiCapGroup = target.auto ? null : target.group;
                    syncViewport(target.auto ? null : fixed);
                    if (request.force || !sdkNow.auto || sdkNow.group === 'audio_only') {
                        raw.setAuto(true);
                    }
                    var v = doc.querySelector('video');
                    if (ceiling && ceiling.bitrate > 0 && raw.setInitialBitrate && (!v || v.currentTime === 0)) {
                        raw.setInitialBitrate(ceiling.bitrate);
                    }
                    if (ceiling) setCappedCeiling(ceiling);
                    notifyUiQualityChanged();
                } else if (target.auto) {
                    raw.setAuto(true);
                } else {
                    raw.setQuality(fixed, !request.force && customTvQualityAdaptive(actual.group, target.group, actual.auto));
                }
                log(request, event + '-after');
                if (!request.force || (raw.canCapAuto && target.group !== 'audio_only')) confirmed(snapshot());
            } catch (e) {
                failed();
            } finally {
                applyingInternal = false;
            }
        } catch (e) {
            // SDK state may be unavailable while it is loading or being replaced; the page sampler tries again.
        } finally {
            busy = false;
        }
    }
    function submit(target, diagnostic, reassert) {
        if (!reassert && desired && customTvQualitySame(desired.target, target)) {
            log({ diagnostic: diagnostic }, 'deferred');
            tick();
            return;
        }
        if (desired) log(desired, 'superseded');
        desired = { target: target, diagnostic: diagnostic, reassert: !!reassert };
        if (pending) log(desired, 'queued');
        tick();
    }
    var flow = {
        tick: tick,
        isPending: function() { return !!pending || !!desired; },
        isAudioOnly: function() { return audioOnly; },
        videoPreference: function() {
            if (videoTarget) return videoTarget;
            if (connect()) {
                var actual = snapshot();
                if (actual.group && actual.group !== 'audio_only') return actual;
            }
            return { auto: true, group: null };
        },
        isInitialized: function() { return modeInitialized; },
        video: function(target, diagnostic, reassert) {
            modeInitialized = true;
            videoTarget = target;
            if (audioOnly) log({ diagnostic: diagnostic }, 'deferred');
            else submit(target, diagnostic, reassert);
        },
        markInitialized: function() { modeInitialized = true; },
        audio: function(value, diagnostic) {
            if (value && !audioOnly) {
                // A manual menu choice made while idle is the viewer's current preference.
                if (!pending && !desired && connect()) {
                    var actual = snapshot();
                    if (actual.group && actual.group !== 'audio_only') videoTarget = actual;
                }
                if (!videoTarget) videoTarget = flow.videoPreference();
            }
            if (!value && !audioOnly) return;
            audioOnly = value;
            owner.__customTvAudioOnlyRequested = value;
            submit(value ? { auto: false, group: 'audio_only' } : videoTarget, diagnostic);
        }
    };
    owner.__customTvQualityFlow = flow;
    return flow;
};

// Install the player shim as soon as the sampler sees the player, and advance pending SDK acknowledgements.
var customTvQualityTick = function(doc) {
    var flow = customTvQualityFlow(doc);
    if (flow) flow.tick();
};
