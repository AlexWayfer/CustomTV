(function() {
    var v = document.querySelector('video');
    var flow = typeof customTvQualityFlow === 'function' ? customTvQualityFlow(document) : null;
    var handoff = typeof customTvAudioHandoff === 'function' && customTvAudioHandoff(document);
    var p = typeof customTvPlayer === 'function' && customTvPlayer(document);
    var q = p && p.getQuality && p.getQuality();
    if (flow && flow.isAudioOnly && flow.isAudioOnly() &&
        (flow.isPending && flow.isPending() || !q || q.group === 'audio_only')) {
        if (handoff) handoff.request(false, null);
        return;
    }
    var diagnostic = customTvDiagnosticCommand(document, 'quality', 'audio-only');
    diagnostic(v, 'request');
    var unstartedVideo = !!v && v.paused && v.currentTime === 0;
    if (handoff && !unstartedVideo) {
        handoff.request(true, diagnostic);
    } else {
        if (handoff) handoff.request(false, null);
        if (flow) flow.audio(true, diagnostic);
    }
})();
