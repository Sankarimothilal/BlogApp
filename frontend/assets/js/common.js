/**
 * BlogSphere Common Client Scripts
 * Handles Dark/Light theme switching, responsive navigation bar & mobile drawer, brand logo, and shared UI helpers.
 */

const DEFAULT_AVATAR_URL = 'https://images.unsplash.com/photo-1535713875002-d1d0cf377fde?auto=format&fit=crop&w=200&q=80';

const BLOGSPHERE_LOGO_SVG = `
  <span class="brand-mark" aria-hidden="true">
    <svg width="19" height="19" viewBox="0 0 24 24" fill="none">
      <path d="M12 2.5 20 7v10l-8 4.5L4 17V7l8-4.5Z" fill="rgba(255,255,255,0.18)" stroke="#ffffff" stroke-width="1.8" stroke-linejoin="round"/>
      <path d="m8.8 16 3.2-8.2L15.2 16M9.8 13.4h4.4" stroke="#ffffff" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
    </svg>
  </span>
`;
window.BLOGSPHERE_LOGO_SVG = BLOGSPHERE_LOGO_SVG;

// Initialize Theme
(function initTheme() {
  const savedTheme = localStorage.getItem('blogsphere_theme') || 'light';
  document.documentElement.setAttribute('data-theme', savedTheme);
})();

function toggleTheme() {
  const current = document.documentElement.getAttribute('data-theme') || 'light';
  const target = current === 'light' ? 'dark' : 'light';
  document.documentElement.setAttribute('data-theme', target);
  localStorage.setItem('blogsphere_theme', target);
  updateThemeIcon();
}

function updateThemeIcon() {
  const current = document.documentElement.getAttribute('data-theme');
  const btn = document.getElementById('theme-toggle-btn');
  if (btn) {
    btn.innerHTML = current === 'dark'
      ? `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="4"/><path d="M12 2v2"/><path d="M12 20v2"/><path d="m4.93 4.93 1.41 1.41"/><path d="m17.66 17.66 1.41 1.41"/><path d="M2 12h2"/><path d="M20 12h2"/><path d="m6.34 17.66-1.41 1.41"/><path d="m19.07 4.93-1.41 1.41"/></svg>`
      : `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>`;
  }
}

function toggleMobileMenu() {
  const drawer = document.getElementById('mobile-nav-drawer');
  const btn = document.getElementById('mobile-menu-toggle');
  if (!drawer || !btn) return;
  const isOpen = drawer.classList.toggle('open');
  btn.setAttribute('aria-expanded', isOpen ? 'true' : 'false');
}
window.toggleMobileMenu = toggleMobileMenu;

// Navigation Bar Renderer / State updater
function renderNavbar(activePage = '') {
  const user = API.auth.getCurrentUser();
  const navContainer = document.getElementById('main-navbar');
  if (!navContainer) return;

  const isHome = document.body.classList.contains('page-home');

  const authButtons = user ? `
    <div class="nav-user-group">
      <a href="notifications.html" class="theme-toggle-btn" title="Notifications" style="position:relative;">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9"/><path d="M10.3 21a1.94 1.94 0 0 0 3.4 0"/></svg>
        <span id="notification-unread-badge" class="badge" hidden style="position:absolute; top:-5px; right:-7px; min-width:18px; padding:2px 5px; border-radius:10px; background:#ef4444; color:white; font-size:0.68rem;">0</span>
      </a>
      <a href="${user.role === 'ROLE_ADMIN' ? 'admin-dashboard.html' : 'dashboard.html'}" class="user-profile-pill">
        <img src="${user.avatarUrl || DEFAULT_AVATAR_URL}" onerror="this.onerror=null;this.src='${DEFAULT_AVATAR_URL}'" class="user-avatar" alt="User">
        <span class="nav-user-name">${(user.fullName || 'User').split(' ')[0]}</span>
      </a>
      <button onclick="API.auth.logout()" class="btn btn-outline btn-sm nav-logout-desktop">Logout</button>
    </div>
  ` : `
    <a href="login.html" class="${isHome ? 'btn btn-ghost btn-sm' : 'btn btn-outline btn-sm'} nav-auth-desktop">Login</a>
    <a href="register.html" class="btn btn-primary btn-sm nav-auth-desktop">Register</a>
  `;

  const mobileAuthActions = user ? `
    <div class="mobile-drawer-auth">
      <a href="${user.role === 'ROLE_ADMIN' ? 'admin-dashboard.html' : 'dashboard.html'}" class="btn btn-primary btn-sm" style="flex:1;">Dashboard</a>
      <button onclick="API.auth.logout()" class="btn btn-outline btn-sm" style="flex:1;">Logout</button>
    </div>
  ` : `
    <div class="mobile-drawer-auth">
      <a href="login.html" class="btn btn-outline btn-sm" style="flex:1;">Login</a>
      <a href="register.html" class="btn btn-primary btn-sm" style="flex:1;">Register</a>
    </div>
  `;

  navContainer.innerHTML = `
    <div class="nav-container">
      <a href="index.html" class="brand-logo">
        ${BLOGSPHERE_LOGO_SVG}
        <span>BlogSphere</span>
      </a>

      <ul class="nav-links">
        <li><a href="index.html" class="${activePage === 'home' ? 'active' : ''}">Home</a></li>
        <li><a href="categories.html" class="${activePage === 'categories' ? 'active' : ''}">Categories</a></li>
        <li><a href="authors.html" class="${activePage === 'authors' ? 'active' : ''}">Authors</a></li>
      </ul>

      <div class="nav-search">
        <svg class="search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>
        <input type="text" id="global-search-input" placeholder="Search blogs..." onkeypress="handleSearch(event)">
      </div>

      <div class="nav-actions">
        <button id="theme-toggle-btn" class="theme-toggle-btn" onclick="toggleTheme()" title="Toggle Light/Dark Theme"></button>
        ${authButtons}
        <button id="mobile-menu-toggle" class="mobile-menu-btn" type="button" onclick="toggleMobileMenu()" aria-label="Toggle navigation menu" aria-expanded="false" aria-controls="mobile-nav-drawer">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
        </button>
      </div>
    </div>

    <div class="mobile-nav-drawer" id="mobile-nav-drawer">
      <div class="mobile-drawer-inner">
        <div class="mobile-drawer-search">
          <svg class="search-icon" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>
          <input type="text" id="mobile-search-input" placeholder="Search blogs..." onkeypress="handleSearch(event)" aria-label="Search blogs">
        </div>
        <ul class="mobile-drawer-links">
          <li><a href="index.html" class="${activePage === 'home' ? 'active' : ''}">Home</a></li>
          <li><a href="categories.html" class="${activePage === 'categories' ? 'active' : ''}">Categories</a></li>
          <li><a href="authors.html" class="${activePage === 'authors' ? 'active' : ''}">Authors</a></li>
        </ul>
        ${mobileAuthActions}
      </div>
    </div>
  `;

  updateThemeIcon();
  startNotificationStream();
}

let notificationStream = null;
let notificationRetryDelay = 1000;
let notificationUnreadCount = 0;
const seenLiveNotificationIds = new Set();

function setNotificationUnreadCount(count) {
  notificationUnreadCount = Math.max(0, Number(count) || 0);
  const badge = document.getElementById('notification-unread-badge');
  if (!badge) return;
  badge.textContent = notificationUnreadCount > 99 ? '99+' : String(notificationUnreadCount);
  badge.hidden = notificationUnreadCount === 0;
  badge.style.display = notificationUnreadCount === 0 ? 'none' : 'inline-block';
}

function registerNotificationHistory(notifications) {
  if (!Array.isArray(notifications)) return;
  notifications.forEach(notification => {
    if (notification?.id != null) seenLiveNotificationIds.add(String(notification.id));
  });
}

function handleNotificationSseFrame(frame, state) {
  let eventName = 'message';
  const data = [];
  let eventId = '';
  frame.split('\n').forEach(line => {
    if (!line || line.startsWith(':')) return;
    const separator = line.indexOf(':');
    const field = separator < 0 ? line : line.slice(0, separator);
    const value = separator < 0 ? '' : line.slice(separator + 1).replace(/^ /, '');
    if (field === 'event') eventName = value;
    else if (field === 'data') data.push(value);
    else if (field === 'id') eventId = value;
  });
  if (eventName === 'unread-count') {
    setNotificationUnreadCount(data.join('\n'));
  } else if (eventName === 'notification' && data.length) {
    if (eventId) state.lastEventId = eventId;
    try {
      const notification = JSON.parse(data.join('\n'));
      if (notification.id == null) notification.id = eventId;
      const id = String(notification.id);
      if (id && seenLiveNotificationIds.has(id)) return;
      if (id) seenLiveNotificationIds.add(id);
      if (!notification.isRead) setNotificationUnreadCount(notificationUnreadCount + 1);
      window.dispatchEvent(new CustomEvent('blogsphere:notification', { detail: notification }));
    } catch (error) {
      console.error('Could not read a live notification event.');
    }
  }
}

function closeNotificationStream() {
  if (!notificationStream) return;
  const current = notificationStream;
  notificationStream = null;
  current.stopped = true;
  clearTimeout(current.retryTimer);
  current.controller?.abort();
}

async function consumeNotificationStream(state) {
  while (!state.stopped && notificationStream === state) {
    state.controller = new AbortController();
    try {
      const headers = { Authorization: `Bearer ${state.token}`, Accept: 'text/event-stream' };
      if (state.lastEventId) headers['Last-Event-ID'] = state.lastEventId;
      const response = await fetch(`${API_BASE}/users/notifications/stream`, {
        headers,
        credentials: 'include',
        signal: state.controller.signal
      });
      if (response.status === 401 || response.status === 403) {
        state.stopped = true;
        break;
      }
      if (!response.ok || !response.body) throw new Error(`Notification stream returned HTTP ${response.status}`);

      notificationRetryDelay = 1000;
      const reader = response.body.getReader();
      const decoder = new TextDecoder();
      let buffer = '';
      while (!state.stopped && notificationStream === state) {
        const chunk = await reader.read();
        if (chunk.done) break;
        buffer += decoder.decode(chunk.value, { stream: true });
        buffer = buffer.replace(/\r\n/g, '\n').replace(/\r/g, '\n');
        let boundary;
        while ((boundary = buffer.indexOf('\n\n')) >= 0) {
          handleNotificationSseFrame(buffer.slice(0, boundary), state);
          buffer = buffer.slice(boundary + 2);
        }
      }
      reader.releaseLock();
    } catch (error) {
      if (state.stopped || error.name === 'AbortError') break;
    }
    if (!state.stopped && notificationStream === state) {
      state.retryTimer = setTimeout(() => consumeNotificationStream(state), notificationRetryDelay);
      notificationRetryDelay = Math.min(notificationRetryDelay * 2, 30000);
      return;
    }
  }
}

function startNotificationStream() {
  const user = API.auth.getCurrentUser();
  const token = localStorage.getItem(STORAGE_TOKEN_KEY);
  if (!user || !token) {
    closeNotificationStream();
    return;
  }
  if (notificationStream?.token === token && !notificationStream.stopped) return;
  closeNotificationStream();
  notificationStream = { token, controller: null, retryTimer: null, stopped: false };
  consumeNotificationStream(notificationStream);
}

window.closeNotificationStream = closeNotificationStream;
window.startNotificationStream = startNotificationStream;
window.setNotificationUnreadCount = setNotificationUnreadCount;
window.registerNotificationHistory = registerNotificationHistory;
window.addEventListener('pagehide', closeNotificationStream);
window.addEventListener('pageshow', event => {
  if (event.persisted) startNotificationStream();
});

function handleSearch(e) {
  if (e.key === 'Enter') {
    const query = e.target.value.trim();
    if (query) {
      window.location.href = `index.html?search=${encodeURIComponent(query)}`;
    }
  }
}

// Auth Guard for protected pages
function requireAuth(allowedRoles = []) {
  const user = API.auth.getCurrentUser();
  if (!user) {
    window.location.href = 'login.html';
    return false;
  }
  if (allowedRoles.length > 0 && !allowedRoles.includes(user.role)) {
    alert("You do not have permission to view this page.");
    window.location.href = 'index.html';
    return false;
  }
  return true;
}

// Relative time helper
function formatTimeAgo(dateString) {
  if (!dateString) return 'recently';
  const date = new Date(dateString);
  const now = new Date();
  const seconds = Math.floor((now - date) / 1000);
  if (seconds < 60) return 'Just now';
  const minutes = Math.floor(seconds / 60);
  if (minutes < 60) return `${minutes}m ago`;
  const hours = Math.floor(minutes / 60);
  if (hours < 24) return `${hours}h ago`;
  const days = Math.floor(hours / 24);
  if (days < 30) return `${days}d ago`;
  return date.toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });
}
