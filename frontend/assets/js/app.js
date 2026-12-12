/* StockFlow shared UI: layout shell, helpers, modal, toast, pagination */
(function () {
  const NAV = [
    ['dashboard.html', 'dashboard', 'Dashboard'],
    ['orders.html', 'orders', 'Sales Orders'],
    ['products.html', 'products', 'Products'],
    ['categories.html', 'categories', 'Categories'],
    ['inventory.html', 'inventory', 'Inventory'],
    ['warehouses.html', 'warehouses', 'Warehouses'],
    ['customers.html', 'customers', 'Customers'],
    ['suppliers.html', 'suppliers', 'Suppliers'],
    ['purchase-orders.html', 'purchase-orders', 'Purchase Orders'],
    ['payments.html', 'payments', 'Payments'],
    ['reports.html', 'reports', 'Reports'],
    ['users.html', 'users', 'Users'],
    ['audit-logs.html', 'audit-logs', 'Audit Logs'],
  ];

  const ICONS = {
    dashboard: '▦', orders: '🧾', products: '📦', categories: '🏷️', inventory: '🏭',
    warehouses: '🏢', customers: '👥', suppliers: '🚚', 'purchase-orders': '📥',
    payments: '💳', reports: '📊', users: '🔐', 'audit-logs': '📜',
  };

  window.SFUI = {
    requireAuth() {
      if (!SF.token()) { location.href = 'login.html'; return false; }
      return true;
    },

    mountLayout(active) {
      const user = SF.user() || {};
      const roles = (user.roles || []).join(', ');
      document.getElementById('app').innerHTML = `
      <div class="layout">
        <aside class="sidebar">
          <div class="brand"><span class="brand-mark">SF</span> StockFlow</div>
          <nav class="nav">
            ${NAV.map(([href, key, label]) => `
              <a href="${href}" class="nav-item ${key === active ? 'active' : ''}">
                <span class="nav-icon">${ICONS[key]}</span>${label}
              </a>`).join('')}
          </nav>
          <div class="sidebar-footer">v1.0.0</div>
        </aside>
        <div class="main">
          <header class="topbar">
            <div class="topbar-title" id="page-title"></div>
            <div class="topbar-user">
              <div class="user-meta"><strong>${escapeHtml(user.fullName || user.username || '')}</strong>
              <span>${escapeHtml(roles)}</span></div>
              <button class="btn btn-ghost" id="btn-logout">Logout</button>
            </div>
          </header>
          <main class="content" id="content"></main>
        </div>
      </div>`;
      document.getElementById('btn-logout').onclick = () => {
        SF.clearSession(); location.href = 'login.html';
      };
      const title = NAV.find(n => n[1] === active);
      if (title) document.getElementById('page-title').textContent = title[2];
    },

    content() { return document.getElementById('content'); },

    toast(msg, type = 'info') {
      let wrap = document.getElementById('sf-toasts');
      if (!wrap) {
        wrap = document.createElement('div');
        wrap.id = 'sf-toasts';
        document.body.appendChild(wrap);
      }
      const el = document.createElement('div');
      el.className = 'toast toast-' + type;
      el.textContent = msg;
      wrap.appendChild(el);
      setTimeout(() => el.remove(), 4000);
    },

    modal(title, bodyHtml, onSubmit) {
      const overlay = document.createElement('div');
      overlay.className = 'modal-overlay';
      overlay.innerHTML = `
        <div class="modal">
          <div class="modal-head"><h3>${escapeHtml(title)}</h3>
            <button class="modal-close" aria-label="Close">&times;</button></div>
          <div class="modal-body">${bodyHtml}</div>
          <div class="modal-foot">
            <button class="btn btn-secondary" data-act="cancel">Cancel</button>
            <button class="btn btn-primary" data-act="save">Save</button>
          </div>
        </div>`;
      document.body.appendChild(overlay);
      const close = () => overlay.remove();
      overlay.querySelector('.modal-close').onclick = close;
      overlay.querySelector('[data-act="cancel"]').onclick = close;
      overlay.querySelector('[data-act="save"]').onclick = async () => {
        try { await onSubmit(overlay); } catch (e) { this.toast(e.message, 'error'); }
      };
      overlay.addEventListener('click', e => { if (e.target === overlay) close(); });
      return { close, el: overlay };
    },

    confirm(message) {
      return new Promise(resolve => {
        const overlay = document.createElement('div');
        overlay.className = 'modal-overlay';
        overlay.innerHTML = `
          <div class="modal modal-sm">
            <div class="modal-body"><p>${escapeHtml(message)}</p></div>
            <div class="modal-foot">
              <button class="btn btn-secondary" data-act="no">No</button>
              <button class="btn btn-danger" data-act="yes">Yes</button>
            </div>
          </div>`;
        document.body.appendChild(overlay);
        overlay.querySelector('[data-act="no"]').onclick = () => { overlay.remove(); resolve(false); };
        overlay.querySelector('[data-act="yes"]').onclick = () => { overlay.remove(); resolve(true); };
      });
    },

    badge(status) {
      const cls = String(status).toLowerCase().replace(/_/g, '-');
      return `<span class="badge badge-${cls}">${escapeHtml(status)}</span>`;
    },

    fmtMoney(n) {
      return '$' + Number(n || 0).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    },
    fmtDate(iso) {
      if (!iso) return '—';
      return new Date(iso).toLocaleString('en-US', { dateStyle: 'medium', timeStyle: 'short' });
    },
    fmtDateOnly(iso) {
      if (!iso) return '—';
      return new Date(iso).toLocaleDateString('en-US', { year: 'numeric', month: 'short', day: 'numeric' });
    },

    table(headers, rows) {
      if (!rows.length) return '<div class="empty-state">No records found</div>';
      return `<div class="table-wrap"><table class="table">
        <thead><tr>${headers.map(h => `<th>${h}</th>`).join('')}</tr></thead>
        <tbody>${rows.join('')}</tbody></table></div>`;
    },

    pager(page, onPage) {
      const { totalPages, number } = page;
      if (totalPages <= 1) return '';
      let html = '<div class="pager">';
      html += `<button class="btn btn-sm" ${number === 0 ? 'disabled' : ''} data-pg="${number - 1}">‹ Prev</button>`;
      const start = Math.max(0, number - 2), end = Math.min(totalPages, number + 3);
      for (let i = start; i < end; i++) {
        html += `<button class="btn btn-sm ${i === number ? 'btn-primary' : ''}" data-pg="${i}">${i + 1}</button>`;
      }
      html += `<button class="btn btn-sm" ${number >= totalPages - 1 ? 'disabled' : ''} data-pg="${number + 1}">Next ›</button>`;
      html += '</div>';
      return html;
    },

    bindPager(container, page, onPage) {
      container.querySelectorAll('[data-pg]').forEach(b => {
        b.onclick = () => onPage(parseInt(b.dataset.pg, 10));
      });
    },

    field(label, inner, full) {
      return `<div class="field ${full ? 'field-full' : ''}"><label>${label}</label>${inner}</div>`;
    },
    input(name, value = '', attrs = '') {
      return `<input name="${name}" value="${escapeHtml(value)}" ${attrs}>`;
    },
    select(name, options, value = '') {
      const opts = options.map(o => {
        const [v, l] = Array.isArray(o) ? o : [o, o];
        return `<option value="${escapeHtml(v)}" ${String(v) === String(value) ? 'selected' : ''}>${escapeHtml(l)}</option>`;
      }).join('');
      return `<select name="${name}">${opts}</select>`;
    },
    textarea(name, value = '', rows = 3) {
      return `<textarea name="${name}" rows="${rows}">${escapeHtml(value)}</textarea>`;
    },
  };

  function escapeHtml(s) {
    return String(s ?? '').replace(/[&<>"']/g, c => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
    }[c]));
  }
  SFUI.escapeHtml = escapeHtml;
})();
