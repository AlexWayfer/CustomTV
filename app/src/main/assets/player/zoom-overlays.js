(function(zoomed) {
  // The page zooms with the picture: Twitch's controls and the audience plaque, which Twitch brings back with every
  // new stream of the quality, would cover the zoomed video.
  var css = '[data-a-target="player-controls"] { opacity: 0 !important; pointer-events: none !important; } ' +
    customTvDisclosureSelector + ' { visibility: hidden !important; }';
  customTvDocs().forEach(function(doc) {
    var style = doc.getElementById('customtv-zoom');
    if (!zoomed) {
      if (style) style.remove();
      return;
    }
    if (!style) {
      style = doc.createElement('style');
      style.id = 'customtv-zoom';
      style.textContent = css;
      (doc.head || doc.documentElement).appendChild(style);
    }
    var area = doc.querySelector && doc.querySelector('[data-a-target="video-ref"]');
    if (area) {
      var r = area.getBoundingClientRect();
      var away = { clientX: r.right + 1, clientY: r.bottom + 1, relatedTarget: doc.body };
      try {
        area.dispatchEvent(new MouseEvent('mouseleave', away));
        area.dispatchEvent(new MouseEvent('mouseout', Object.assign({ bubbles: true }, away)));
      } catch (e) {}
    }
  });
})
