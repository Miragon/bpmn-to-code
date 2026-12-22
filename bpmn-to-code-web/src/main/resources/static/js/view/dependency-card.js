import { copyWithFeedback } from '../dom/copy-button.js';
import { html, render } from '../dom/html.js';

export class DependencyCard {
    #card = document.getElementById('runtime-dep-card');
    #hint = document.getElementById('runtime-dep-hint');
    #banner = document.getElementById('runtime-dep-unpublished');
    #tabs = document.getElementById('runtime-dep-tabs');
    #snippet = document.getElementById('runtime-dep-snippet');

    constructor({ onError }) {
        const copyButton = document.getElementById('runtime-dep-copy-btn');
        copyButton.addEventListener('click', () => {
            copyWithFeedback(copyButton, this.#snippet.textContent).catch(onError);
        });
    }

    render(dependency) {
        this.#card.style.display = dependency ? 'block' : 'none';
        if (!dependency) return;
        render(this.#hint, html`Generated code imports from <code>${dependency.importedFrom}</code>. Add <code>${dependency.name}</code> to your build.`);
        this.#renderBanner(dependency);
        this.#renderTabs(dependency.snippets);
    }

    #renderBanner(dependency) {
        this.#banner.hidden = !dependency.isUnpublished;
        render(this.#banner, html`<strong>Not published yet.</strong> <code>${dependency.name}</code> is experimental and not on ${dependency.registry} yet, so the command below does not work. To compile without it, tick "Include library sources in the ZIP".`);
    }

    #renderTabs(snippets) {
        render(this.#tabs, html`${snippets.map(({ label }) => html`<button type="button" class="runtime-dep-tab">${label}</button>`)}`);
        [...this.#tabs.children].forEach((tab, index) => {
            tab.addEventListener('click', () => this.#selectTab(tab, snippets[index]));
        });
        this.#selectTab(this.#tabs.firstElementChild, snippets[0]);
    }

    #selectTab(selectedTab, snippet) {
        for (const tab of this.#tabs.children) tab.classList.toggle('runtime-dep-tab-active', tab === selectedTab);
        this.#snippet.textContent = snippet?.code ?? '';
    }
}
