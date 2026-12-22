import { codeFile, highlightCodeIn } from '../dom/code-file.js';
import { copyWithFeedback } from '../dom/copy-button.js';
import { html, render } from '../dom/html.js';
import { copyIcon, downloadIcon } from '../dom/icons.js';
import { saveFile } from '../dom/save-file.js';

const HIGHLIGHT_CLASSES = { KOTLIN: 'kotlin', JAVA: 'java', CSHARP: 'csharp', TYPESCRIPT: 'typescript' };

const ACTIONS = html`<div class="code-file-actions">
    <button type="button" class="btn-copy">${copyIcon} Copy</button>
    <button type="button" class="btn-download">${downloadIcon} Download</button>
</div>`;

export class GeneratedFiles {
    #element = document.getElementById('results-content');
    #onError;

    constructor({ onError }) {
        this.#onError = onError;
    }

    render(files, outputLanguage) {
        const highlightClass = HIGHLIGHT_CLASSES[outputLanguage];
        render(this.#element, html`${files.map(file => codeFile({
            title: file.fileName,
            meta: file.processId ? `Process: ${file.processId}` : 'Shared across processes',
            content: file.content,
            highlightClass,
            actions: ACTIONS,
        }))}`);
        [...this.#element.children].forEach((item, index) => this.#listenTo(item, files[index]));
        highlightCodeIn(this.#element);
    }

    #listenTo(item, file) {
        const copyButton = item.querySelector('.btn-copy');
        copyButton.addEventListener('click', () => {
            copyWithFeedback(copyButton, file.content).catch(this.#onError);
        });
        item.querySelector('.btn-download').addEventListener('click', () => {
            saveFile(file.fileName, new Blob([file.content], { type: 'text/plain' }));
        });
    }
}
