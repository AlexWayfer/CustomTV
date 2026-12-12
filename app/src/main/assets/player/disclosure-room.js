(function(startDp, endDp, topDp, alignStart) {
  window.__customTvDisclosureRoom = {
    start: startDp,
    end: endDp,
    top: topDp === undefined ? 8 : topDp,
    alignStart: !!alignStart
  };
  customTvDocs().forEach(customTvApplyDisclosureRoom);
})
