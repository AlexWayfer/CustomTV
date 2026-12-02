(function() {
  function closeDoc(doc) {
    if (!doc || !doc.querySelector) return;
    var settingsMenu = doc.querySelector('[data-a-target="player-settings-menu"]');
    if (settingsMenu) {
      var settingsBtn = doc.querySelector('[data-a-target="player-settings-button"]');
      if (settingsBtn && settingsBtn.click) settingsBtn.click();
    }
    var modal = doc.querySelector('.tw-modal-layer .tw-modal, .tw-modal-layer [role="dialog"]');
    if (modal) {
      var closeBtn = doc.querySelector('.tw-modal-layer .tw-modal-header__button button');
      if (closeBtn && closeBtn.click) {
        closeBtn.click();
      } else if (modal.parentElement) {
        try {
          modal.parentElement.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
        } catch (e) {}
      }
    }
    var chapters = doc.querySelector('.chapter-select-button__chapters [role="dialog"]');
    if (chapters && chapters.offsetHeight) {
      var chaptersRoot = chapters.closest('.chapter-select-button__chapters');
      var next = chaptersRoot && chaptersRoot.nextElementSibling;
      var chapterBtn = next && ((next.matches && next.matches('button')) ? next : next.querySelector('button'));
      if (chapterBtn && chapterBtn.click) chapterBtn.click();
    }
    var copy = doc.querySelector('.player-overlay-background--darkness-3 .copy-button');
    if (copy && copy.offsetHeight) {
      var shareDialog = copy.closest('.player-overlay-background--darkness-3');
      var btns = shareDialog ? shareDialog.querySelectorAll('button[aria-label]') : [];
      for (var i = 0; i < btns.length; i++) {
        if (!btns[i].closest('.copy-button')) {
          btns[i].click();
          break;
        }
      }
    }
  }
  customTvDocs().forEach(closeDoc);
})();
