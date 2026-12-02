(function(start, end) {
    // buffered is the intersection of audio and video; it can hide old data in either track.
    // Keep the SDK's scheduling, but remove the entire requested interval from every track.
    var sink = this;
    Object.keys(sink.sourceBuffers).forEach(function(track) {
        var queue = sink.sourceBuffers[track];
        queue.schedule(function(buffer) {
            var first = Math.max(0, start);
            var duration = sink.mediaSource.duration;
            // The duration can change while a queued operation waits for an append to finish.
            if (!isNaN(duration) && first < duration && first < end) buffer.remove(first, end);
        });
        if (start <= 0 && isFinite(end) && end > 0) {
            queue.schedule(function(buffer) {
                var duration = sink.mediaSource.duration;
                var ranges = buffer && buffer.buffered;
                // A live pause can append one in-flight tail chunk at its old position after removing [0, Infinity).
                // Clear any range stranded far ahead of the active live window once back-buffer eviction runs.
                if ((duration === Infinity || duration >= 1e8) && ranges && ranges.length > 1) {
                    var activeEnd = ranges.end(0);
                    var nextStart = ranges.start(1);
                    if (activeEnd >= end && nextStart - activeEnd > 60 && nextStart < duration) {
                        buffer.remove(nextStart, Infinity);
                    }
                }
            });
        }
    });
})
