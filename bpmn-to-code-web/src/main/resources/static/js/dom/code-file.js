import { html } from './html.js';

export function codeFile({ title, meta, content, highlightClass, actions = [] }) {
    return html`<div class="code-file">
        <div class="code-file-header">
            <div class="code-file-title-group">
                <div class="code-file-title">${title}</div>
                <div class="code-file-meta">${meta}</div>
            </div>
            ${actions}
        </div>
        <div class="code-preview">
            <pre><code class="language-${highlightClass}">${content}</code></pre>
        </div>
    </div>`;
}

export function highlightCodeIn(element) {
    element.querySelectorAll('pre code').forEach(block => hljs.highlightElement(block));
}
