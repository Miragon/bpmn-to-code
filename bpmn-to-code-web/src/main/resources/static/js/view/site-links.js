export function renderVersion(version) {
    if (!version) return;
    const badge = document.getElementById('version-badge');
    badge.textContent = version;
    badge.style.display = 'inline-flex';
}

export function renderLegalLinks({ imprintUrl, privacyUrl }) {
    renderLink(document.getElementById('imprint-link'), imprintUrl);
    renderLink(document.getElementById('privacy-link'), privacyUrl);
}

function renderLink(link, url) {
    link.style.display = url ? 'inline' : 'none';
    if (url) link.href = url;
}
