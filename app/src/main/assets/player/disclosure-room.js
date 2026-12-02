(function(startDp, endDp) {
  window.__customTvDisclosureRoom = { right: endDp, span: startDp + endDp };
  customTvDocs().forEach(customTvApplyDisclosureRoom);
})
