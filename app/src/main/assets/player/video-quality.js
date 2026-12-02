(function() {
    var diagnostic = customTvDiagnosticCommand(document, 'quality', 'video-return');
    diagnostic(document.querySelector('video'), 'request');
    var handoff = document.defaultView && document.defaultView.__customTvAudioHandoff;
    var flow = typeof customTvQualityFlow === 'function' ? customTvQualityFlow(document) : null;
    if (flow && flow.isAudioOnly && flow.isAudioOnly()) {
        if (handoff) handoff.request(false, null);
        flow.audio(false, diagnostic);
    } else if (handoff) {
        handoff.request(false, diagnostic);
    } else if (flow) {
        flow.audio(false, diagnostic);
    }
})();
