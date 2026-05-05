const ADMIN_TOKEN_KEY = 'adminToken';
const ADMIN_PROFILE_KEY = 'adminProfile';

const token = localStorage.getItem(ADMIN_TOKEN_KEY);
if (!token) {
  window.location.replace('login.html');
}

const profileRaw = localStorage.getItem(ADMIN_PROFILE_KEY);
if (profileRaw) {
  try {
    const profile = JSON.parse(profileRaw);
    const usernameEl = document.getElementById('admin-username');
    if (profile && profile.username && usernameEl) {
      usernameEl.textContent = profile.username;
    }
  } catch (error) {
    localStorage.removeItem(ADMIN_PROFILE_KEY);
  }
}

const logoutButton = document.getElementById('admin-logout');
if (logoutButton) {
  logoutButton.addEventListener('click', () => {
    localStorage.removeItem(ADMIN_TOKEN_KEY);
    localStorage.removeItem(ADMIN_PROFILE_KEY);
    window.location.replace('login.html');
  });
}

const errorEl = document.getElementById('overview-error');

function showError(message) {
  if (!errorEl) return;
  errorEl.textContent = message;
  errorEl.hidden = false;
}

function updateSummary(summary) {
  const summaryMap = {
    'summary-movie-count': summary?.movieCount,
    'summary-user-count': summary?.userCount,
    'summary-actor-count': summary?.actorCount,
    'summary-admin-count': summary?.adminCount,
  };
  Object.entries(summaryMap).forEach(([id, value]) => {
    const el = document.getElementById(id);
    if (el) {
      const numericValue = Number(value ?? 0);
      el.textContent = Number.isNaN(numericValue) ? '0' : numericValue.toLocaleString();
    }
  });
}

function renderBarChart(containerId, items) {
  const container = document.getElementById(containerId);
  if (!container) return;
  container.innerHTML = '';
  const values = items.map((item) => Number(item.value ?? 0));
  const maxValue = Math.max(...values, 1);
  items.forEach((item) => {
    const barItem = document.createElement('div');
    barItem.className = 'bar-item';

    const barValue = document.createElement('div');
    barValue.className = 'bar-value';
    const numericValue = Number(item.value ?? 0);
    barValue.textContent = Number.isNaN(numericValue) ? '0' : numericValue.toLocaleString();

    const barFill = document.createElement('div');
    barFill.className = 'bar-fill';
    barFill.style.height = `${(Number.isNaN(numericValue) ? 0 : numericValue / maxValue) * 100}%`;

    const barLabel = document.createElement('div');
    barLabel.className = 'bar-label';
    barLabel.textContent = item.label ?? '';

    barItem.appendChild(barValue);
    barItem.appendChild(barFill);
    barItem.appendChild(barLabel);
    container.appendChild(barItem);
  });
}

async function loadOverview() {
  try {
    const response = await fetch('/api/admin/overview', {
      headers: {
        Authorization: `Bearer ${token}`,
      },
    });
    if (response.status === 401) {
      localStorage.removeItem(ADMIN_TOKEN_KEY);
      localStorage.removeItem(ADMIN_PROFILE_KEY);
      window.location.replace('login.html');
      return;
    }
    const payload = await response.json();
    if (!payload.success) {
      showError(payload.message || '加载总览数据失败');
      return;
    }
    updateSummary(payload.data.summary);
    renderBarChart('movie-type-chart', payload.data.movieTypeDistribution || []);
    renderBarChart('user-registration-chart', payload.data.userRegistrations || []);
  } catch (error) {
    showError('无法连接后台服务，请稍后再试。');
  }
}

loadOverview();
