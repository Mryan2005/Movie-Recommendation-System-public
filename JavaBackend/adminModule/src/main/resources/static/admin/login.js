const ADMIN_TOKEN_KEY = 'adminToken';
const ADMIN_PROFILE_KEY = 'adminProfile';

const form = document.getElementById('admin-login-form');
const errorEl = document.getElementById('login-error');
const submitButton = document.getElementById('login-submit');

if (localStorage.getItem(ADMIN_TOKEN_KEY)) {
  window.location.replace('index.html');
}

function showError(message) {
  if (!errorEl) return;
  errorEl.textContent = message;
  errorEl.hidden = false;
}

function setLoading(loading) {
  if (!submitButton) return;
  submitButton.disabled = loading;
  submitButton.textContent = loading ? '正在登录...' : '登录';
}

if (form) {
  form.addEventListener('submit', async (event) => {
    event.preventDefault();
    if (errorEl) errorEl.hidden = true;
    const formData = new FormData(form);
    const username = String(formData.get('username') || '').trim();
    const password = String(formData.get('password') || '').trim();
    if (!username || !password) {
      showError('请输入账号和密码。');
      return;
    }
    setLoading(true);
    try {
      const response = await fetch('/api/admin/login', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        body: JSON.stringify({ username, password }),
      });
      const payload = await response.json();
      if (!response.ok || !payload.success) {
        showError(payload.message || '登录失败，请检查账号或密码。');
        return;
      }
      localStorage.setItem(ADMIN_TOKEN_KEY, payload.data.token);
      localStorage.setItem(ADMIN_PROFILE_KEY, JSON.stringify(payload.data.profile));
      window.location.replace('index.html');
    } catch (error) {
      showError('无法连接后台服务，请稍后再试。');
    } finally {
      setLoading(false);
    }
  });
}
