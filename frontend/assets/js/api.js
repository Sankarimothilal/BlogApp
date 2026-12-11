/**
 * BlogSphere Centralized API Service
 * Connects to Spring Boot backend at http://localhost:8080/api
 * Uses the Spring Boot backend for application data.
 */

const API_BASE = 'http://localhost:8080/api';
const API_ORIGIN = new URL(API_BASE).origin;

function normalizeAvatarUrl(value) {
  if (typeof value !== 'string' || !value.trim()) return value;
  const url = value.trim();
  try {
    return new URL(url, `${API_ORIGIN}/`).toString();
  } catch (error) {
    return value;
  }
}

function normalizeAvatarFields(value) {
  if (Array.isArray(value)) {
    value.forEach(normalizeAvatarFields);
  } else if (value && typeof value === 'object') {
    Object.keys(value).forEach(key => {
      if (key === 'avatarUrl' || key === 'userAvatar') value[key] = normalizeAvatarUrl(value[key]);
      else normalizeAvatarFields(value[key]);
    });
  }
  return value;
}

// --- Local Storage Helpers ---
const STORAGE_TOKEN_KEY = 'blogsphere_token';
const STORAGE_USER_KEY = 'blogsphere_user';

// Generic Fetch function with JWT Authorization
async function request(endpoint, options = {}) {
  const token = localStorage.getItem(STORAGE_TOKEN_KEY);
  const url = `${API_BASE}${endpoint}`;
  const method = (options.method || 'GET').toUpperCase();
  const headers = {
    'Content-Type': 'application/json',
    ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
    ...(options.headers || {})
  };

  try {
    const res = await fetch(url, { ...options, headers, credentials: 'include' });
    if (!res.ok) {
      if (res.status === 401) {
        localStorage.removeItem(STORAGE_TOKEN_KEY);
        localStorage.removeItem(STORAGE_USER_KEY);
      }
      const errData = await res.json().catch(() => ({}));
      const error = new Error(errData.message || errData.error || `HTTP error ${res.status}`);
      error.status = res.status;
      error.data = errData;
      error.url = url;
      error.method = method;
      throw error;
    }
    const data = await res.json();
    if (data && data.success === false) {
      const error = new Error(data.message || data.error || 'The request was not completed successfully.');
      error.status = res.status;
      error.data = data;
      error.url = url;
      error.method = method;
      throw error;
    }
    return normalizeAvatarFields(data);
  } catch (error) {
    throw error;
  }
}

// Global API Object
const API = {
  // Auth methods
  auth: {
    async login(email, password) {
      const res = await request('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email, password })
      });
      if (!res.data || !res.data.token) throw new Error(res.message || 'Login response was incomplete.');
      localStorage.setItem(STORAGE_TOKEN_KEY, res.data.token);
      localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(res.data));
      return res.data;
    },

    async register(fullName, email, password) {
      const res = await request('/auth/register', {
        method: 'POST',
        body: JSON.stringify({ fullName, email, password })
      });
      if (!res.data || !res.data.token) throw new Error(res.message || 'Registration response was incomplete.');
      localStorage.setItem(STORAGE_TOKEN_KEY, res.data.token);
      localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(res.data));
      return res.data;
    },

    async sendPasswordResetCode(email) {
      const res = await request('/auth/forgot-password', {
        method: 'POST',
        body: JSON.stringify({ email })
      });
      return res.data || res;
    },

    async verifyResetCode(email, code) {
      const res = await request('/auth/verify-code', {
        method: 'POST',
        body: JSON.stringify({ email, code })
      });
      return res.data || res;
    },

    async resetPassword(resetToken, newPassword) {
      const res = await request('/auth/reset-password', {
        method: 'POST',
        body: JSON.stringify({ resetToken, newPassword })
      });
      return res.data || res;
    },

    async logout() {
      if (typeof window.closeNotificationStream === 'function') window.closeNotificationStream();
      try {
        await request('/auth/logout', { method: 'POST' });
      } catch (error) {
        // Always clear local authentication if the server cannot be reached.
      } finally {
        localStorage.removeItem(STORAGE_TOKEN_KEY);
        localStorage.removeItem(STORAGE_USER_KEY);
        window.location.href = 'login.html';
      }
    },

    getCurrentUser() {
      const u = localStorage.getItem(STORAGE_USER_KEY);
      if (!u) return null;
      const user = normalizeAvatarFields(JSON.parse(u));
      localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(user));
      return user;
    },

    isAuthenticated() {
      return !!localStorage.getItem(STORAGE_TOKEN_KEY);
    }
  },

  // User & Settings methods
  users: {
    async uploadAvatar(file) {
      const formData = new FormData();
      formData.append('file', file);
      const token = localStorage.getItem(STORAGE_TOKEN_KEY);
      const response = await fetch(`${API_BASE}/users/profile/avatar`, {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        body: formData
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false || !result.data?.avatarUrl) {
        const error = new Error(result.message || result.error || `HTTP error ${response.status}`);
        error.status = response.status;
        error.data = result;
        throw error;
      }
      const avatarUrl = normalizeAvatarUrl(result.data.avatarUrl);
      const currentUser = API.auth.getCurrentUser();
      if (currentUser) {
        currentUser.avatarUrl = avatarUrl;
        localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(currentUser));
      }
      return { ...result.data, avatarUrl };
    },

    async updateProfile(profileData) {
      const res = await request('/users/profile', {
        method: 'PUT',
        body: JSON.stringify(profileData)
      });
      const currentUser = API.auth.getCurrentUser();
      if (currentUser) {
        currentUser.fullName = profileData.fullName || currentUser.fullName;
        currentUser.bio = profileData.bio !== undefined ? profileData.bio : currentUser.bio;
        currentUser.avatarUrl = normalizeAvatarUrl(profileData.avatarUrl || currentUser.avatarUrl);
        localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(currentUser));
      }
      return res.data;
    },

    async changePassword(passwordData) {
      return await request('/users/password', {
        method: 'PUT',
        body: JSON.stringify(passwordData)
      });
    },

    async getReaderDashboard() {
      const res = await request('/users/reader-dashboard');
      return res.data;
    },

    async getMyAuthorRequest() {
      const res = await request('/users/me/author-requests');
      return res.data;
    },

    async submitAuthorRequest(reason) {
      const res = await request('/users/me/author-requests', {
        method: 'POST',
        body: JSON.stringify({ reason })
      });
      return res.data;
    },

    async getAllAuthors() {
      const res = await request('/users/authors');
      return res.data;
    },

    async getAuthorProfile(authorId) {
      const res = await request(`/users/${authorId}/profile`);
      return res.data;
    },

    async refreshCurrentUserProfile() {
      const currentUser = API.auth.getCurrentUser();
      if (!currentUser || !Number.isSafeInteger(Number(currentUser.id)) || Number(currentUser.id) <= 0) return currentUser;
      const profile = await API.users.getAuthorProfile(Number(currentUser.id));
      currentUser.avatarUrl = normalizeAvatarUrl(profile.avatarUrl);
      localStorage.setItem(STORAGE_USER_KEY, JSON.stringify(currentUser));
      return currentUser;
    },

    async getAuthorPosts(authorId, params = {}) {
      const qs = new URLSearchParams(params).toString();
      const res = await request(`/users/${authorId}/posts${qs ? `?${qs}` : ''}`);
      return res.data;
    },

    async getMyReports(params = {}) {
      const qs = new URLSearchParams(params).toString();
      const res = await request(`/users/me/reports${qs ? `?${qs}` : ''}`);
      return res.data;
    }
  },

  media: {
    async uploadImage(file) {
      const formData = new FormData();
      formData.append('file', file);
      const token = localStorage.getItem(STORAGE_TOKEN_KEY);
      const response = await fetch(`${API_BASE}/media/upload`, {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        body: formData
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false || !result.data?.url) {
        const error = new Error(result.message || result.error || `HTTP error ${response.status}`);
        error.status = response.status;
        error.data = result;
        throw error;
      }
      return {
        ...result.data,
        url: new URL(result.data.url, API_BASE).toString()
      };
    },

    async uploadVideo(file) {
      const formData = new FormData();
      formData.append('file', file);
      const token = localStorage.getItem(STORAGE_TOKEN_KEY);
      const response = await fetch(`${API_BASE}/media/video`, {
        method: 'POST',
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        body: formData
      });
      const result = await response.json().catch(() => ({}));
      if (!response.ok || result.success === false || !result.data?.url) {
        const error = new Error(result.message || result.error || `HTTP error ${response.status}`);
        error.status = response.status;
        error.data = result;
        throw error;
      }
      return {
        ...result.data,
        url: new URL(result.data.url, API_ORIGIN).toString()
      };
    }
  },

  // Post methods
  posts: {
    async getMine(params = {}) {
      const qs = new URLSearchParams(params).toString();
      const res = await request(`/users/me/posts${qs ? `?${qs}` : ''}`);
      return res.data;
    },

    async getAll(params = {}) {
      const qs = new URLSearchParams(params).toString();
      const res = await request(`/posts?${qs}`);
      return res.data;
    },

    async getFeatured() {
      const res = await request('/posts/featured');
      return res.data;
    },

    async getById(id) {
      const res = await request(`/posts/${id}`);
      return res.data;
    },

    async create(postData) {
      const res = await request('/posts', {
        method: 'POST',
        body: JSON.stringify(postData)
      });
      return res.data;
    },

    async update(id, postData) {
      const res = await request(`/posts/${id}`, {
        method: 'PUT',
        body: JSON.stringify(postData)
      });
      return res.data;
    },

    async delete(id) {
      const postId = Number(id);
      if (!Number.isSafeInteger(postId) || postId <= 0) throw new Error('A valid blog ID is required to delete this blog.');
      const res = await request(`/posts/${postId}`, { method: 'DELETE' });
      if (!res || res.success !== true) {
        const error = new Error(res?.message || 'The server did not confirm blog deletion.');
        error.status = 200;
        error.method = 'DELETE';
        error.url = `${API_BASE}/posts/${postId}`;
        throw error;
      }
      return true;
    }
  },

  // Comments
  comments: {
    async getByPost(postId) {
      const res = await request(`/posts/${postId}/comments`);
      return res.data;
    },

    async add(postId, content) {
      const res = await request(`/posts/${postId}/comments`, {
        method: 'POST',
        body: JSON.stringify({ content })
      });
      if (!res.data) throw new Error(res.message || 'Comment was not saved.');
      return res.data;
    }
  },

  // Interactions (Like, Bookmark, Follow)
  interactions: {
    async toggleLike(postId) {
      const res = await request(`/posts/${postId}/like`, { method: 'POST' });
      if (!res.data) throw new Error(res.message || 'Like was not updated.');
      return res.data;
    },

    async toggleBookmark(postId) {
      const res = await request(`/posts/${postId}/bookmark`, { method: 'POST' });
      if (!res.data) throw new Error(res.message || 'Bookmark was not updated.');
      return res.data;
    },

    async toggleFollow(authorId) {
      const res = await request(`/users/${authorId}/follow`, { method: 'POST' });
      if (!res.data || typeof res.data.following !== 'boolean' || !Number.isFinite(Number(res.data.followersCount))) {
        throw new Error(res.message || 'The server returned an invalid follow response.');
      }
      return res.data;
    },

    async reportPost(postId, reportData) {
      const res = await request(`/posts/${postId}/report`, {
        method: 'POST',
        body: JSON.stringify(reportData)
      });
      if (res.success !== true) throw new Error(res.message || 'The report was not submitted.');
      return res;
    }
  },

  // Categories
  categories: {
    async getAll() {
      const res = await request('/categories');
      return res.data;
    }
  },

  // Dashboards
  dashboard: {
    async getUserDashboard(range = '7d') {
      const res = await request(`/users/dashboard?range=${encodeURIComponent(range)}`);
      return res.data;
    },

    async getAdminDashboard() {
      const res = await request('/admin/dashboard');
      return res.data;
    }
  },

  // Admin Methods (Issues 2 & 3)
  admin: {
    async getAuthorRequests() {
      const res = await request('/admin/author-requests');
      return res.data;
    },

    async decideAuthorRequest(id, status) {
      const res = await request(`/admin/author-requests/${id}`, {
        method: 'PUT',
        body: JSON.stringify({ status })
      });
      return res.data;
    },

    async getAllUsers() {
      const res = await request('/admin/users');
      return res.data;
    },

    async updateUserRole(userId, newRole) {
      const res = await request(`/admin/users/${userId}/role`, {
        method: 'PUT',
        body: JSON.stringify({ role: newRole })
      });
      return res.data;
    },

    async deleteUser(userId) {
      await request(`/admin/users/${userId}`, { method: 'DELETE' });
      return true;
    },

    async getAllComments() {
      const res = await request('/admin/comments');
      return res.data;
    },

    async deleteComment(commentId) {
      await request(`/admin/comments/${commentId}`, { method: 'DELETE' });
      return true;
    },

    async updateReportStatus(reportId, status = 'REVIEWED') {
      const res = await request(`/admin/reports/${reportId}`, {
        method: 'PUT',
        body: JSON.stringify({ status })
      });
      return res.data;
    }
  },

  // Notifications
  notifications: {
    async getAll() {
      const res = await request('/users/notifications');
      if (typeof window.registerNotificationHistory === 'function') window.registerNotificationHistory(res.data);
      return res.data;
    },

    async markRead(notificationId) {
      const res = await request(`/users/notifications/${notificationId}/read`, { method: 'PUT' });
      return res.data;
    },

    async markAllRead() {
      const res = await request('/users/notifications/read-all', { method: 'PUT' });
      return res.data;
    }
  }
};
