(() => {
  const tabs = document.querySelectorAll('[data-category-tab]');
  if (!tabs.length) return;
  let pendingNavigation = 0;

  const clearPending = () => {
    if (pendingNavigation) window.clearTimeout(pendingNavigation);
    pendingNavigation = 0;
  };

  tabs.forEach(tab => {
    tab.addEventListener('click', event => {
      if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
      event.preventDefault();
      clearPending();
      pendingNavigation = window.setTimeout(() => {
        window.location.assign(tab.href);
      }, 260);
    });

    tab.addEventListener('dblclick', event => {
      event.preventDefault();
      clearPending();
      const refreshUrl = tab.dataset.refreshUrl;
      if (refreshUrl) window.location.assign(refreshUrl);
    });
  });
})();
