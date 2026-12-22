import { html, render } from '../dom/html.js';

const KILOBYTE = 1024;
const MEGABYTE = KILOBYTE * KILOBYTE;

export class FileList {
    #element = document.getElementById('file-list');
    #onSelect;
    #onRemove;

    constructor({ onSelect, onRemove }) {
        this.#onSelect = onSelect;
        this.#onRemove = onRemove;
    }

    render(files, selectedFile) {
        render(this.#element, html`${files.map(file => itemOf(file, file === selectedFile))}`);
        [...this.#element.children].forEach((item, index) => this.#listenTo(item, files[index]));
    }

    #listenTo(item, file) {
        item.addEventListener('click', () => this.#onSelect(file));
        item.querySelector('.file-item-remove').addEventListener('click', event => {
            event.stopPropagation();
            this.#onRemove(file);
        });
    }
}

function itemOf(file, isSelected) {
    return html`<div class="file-item ${isSelected ? 'file-item-active' : ''}">
        <div class="file-item-info">
            <span class="file-item-name">${file.name}</span>
            <span class="file-item-size">${formatFileSize(file.size)}</span>
        </div>
        <button type="button" class="file-item-remove" aria-label="Remove ${file.name}">&times;</button>
    </div>`;
}

function formatFileSize(bytes) {
    if (bytes < KILOBYTE) return `${bytes} B`;
    if (bytes < MEGABYTE) return `${(bytes / KILOBYTE).toFixed(1)} KB`;
    return `${(bytes / MEGABYTE).toFixed(1)} MB`;
}
