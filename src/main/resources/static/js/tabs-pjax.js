(() => {
  const MAIN_SEL = 'main.app-main';
  const TAB_SEL = '.tabs .tab-link';
  const PROGRESS_SEL = '#pjaxProgress';
  let inFlight = null; // AbortController

  function sameOrigin(url) {
    try {
      const u = new URL(url, window.location.href);
      return u.origin === window.location.origin;
    } catch {
      return false;
    }
  }

  function pathOf(href) {
    try { return new URL(href, window.location.href).pathname; }
    catch { return href || ''; }
  }

  function setActiveTabs(urlPath) {
    document.querySelectorAll(TAB_SEL).forEach(a => {
      const href = a.getAttribute('href') || '';
      const path = pathOf(href);
      const selected = path === urlPath || (urlPath === '/' && path === '/main');
      a.classList.toggle('active', selected);
      if (selected) a.setAttribute('aria-current', 'page'); else a.removeAttribute('aria-current');
    });
  }

  function setLoadingTab(urlPath, isLoading) {
    document.querySelectorAll(TAB_SEL).forEach(a => {
      const href = a.getAttribute('href') || '';
      const path = pathOf(href);
      const match = (path === urlPath || (urlPath === '/' && path === '/main'));
      if (match) a.classList.toggle('is-loading', !!isLoading);
      else a.classList.remove('is-loading');
    });
  }

  function showProgress(on) {
    const p = document.querySelector(PROGRESS_SEL);
    if (!p) return;
    p.classList.toggle('is-active', !!on);
  }

  async function fetchPage(url, signal) {
    const res = await fetch(url, {
      method: 'GET',
      headers: { 'X-Requested-With': 'PJAX', 'Accept': 'text/html' },
      cache: 'no-store',
      credentials: 'same-origin',
      signal
    });
    if (res.redirected || !res.ok) throw new Error(`HTTP ${res.status}`);
    const html = await res.text();
    const doc = new DOMParser().parseFromString(html, 'text/html');
    const newMain = doc.querySelector(MAIN_SEL);
    if (!newMain) throw new Error('Missing app main in response');
    const titleEl = doc.querySelector('title');
    return {
      html: newMain.innerHTML,
      title: titleEl ? (titleEl.textContent || '') : '',
    };
  }

  function swapIntoMain(main, payload, request, url, push) {
    // Keep current content visible until swap, lock height to prevent jump.
    const rect = main.getBoundingClientRect();
    main.style.setProperty('--main-min-height', `${Math.max(200, rect.height)}px`);

    const apply = () => {
      // View transitions run asynchronously. A newer click may already own the page.
      if (request.signal.aborted) return;
      if (push) history.pushState({ pjax: true }, '', url);
      main.innerHTML = payload.html;
      if (payload.title) document.title = payload.title;

      try { if (window.__applyThemeToggle) window.__applyThemeToggle(); } catch {}
      try { if (window.__rebindAfterSwap) window.__rebindAfterSwap(); } catch {}
      document.dispatchEvent(new Event('clamav:page-ready'));

      // Release height lock after paint
      requestAnimationFrame(() => setTimeout(() => {
        main.style.removeProperty('--main-min-height');
      }, 50));
    };

    if (document.startViewTransition) document.startViewTransition(apply);
    else apply();
  }

  async function navigate(url, { push = true } = {}) {
    if (!sameOrigin(url)) { window.location.href = url; return; }

    const main = document.querySelector(MAIN_SEL);
    if (!main) { window.location.href = url; return; }

    const targetPath = pathOf(url);

    // Immediate feedback (no blank screen): active tab + spinner + progress bar
    setActiveTabs(targetPath);
    setLoadingTab(targetPath, true);
    showProgress(true);

    // All tabs contain live or account-specific data. Fetch on demand and let
    // the most recent navigation own the content, history and progress state.
    inFlight?.abort();
    const request = new AbortController();
    inFlight = request;
    try {
      const payload = await fetchPage(url, request.signal);
      if (!request.signal.aborted) swapIntoMain(main, payload, request, url, push);
    } catch {
      if (!request.signal.aborted) window.location.href = url;
    } finally {
      if (request === inFlight) {
        setLoadingTab(targetPath, false);
        showProgress(false);
      }
    }
  }

  function onClick(e) {
    const a = e.target.closest('a');
    if (!a) return;
    if (!a.matches(TAB_SEL)) return;

    if (e.defaultPrevented) return;
    if (e.button !== 0) return;
    if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;

    const href = a.getAttribute('href');
    if (!href || href.startsWith('#')) return;

    e.preventDefault();
    navigate(href, { push: true });
  }

  window.addEventListener('click', onClick, true);
  window.addEventListener('popstate', () => navigate(window.location.href, { push: false }));

  setActiveTabs(window.location.pathname);
})();
