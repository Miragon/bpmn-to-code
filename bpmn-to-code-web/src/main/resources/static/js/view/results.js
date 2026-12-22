import { saveFile } from '../dom/save-file.js';

/**
 * The results section: shows a generation through its parts and packs it into a ZIP file.
 */
export class Results {
    #section = document.getElementById('results-section');
    #includeSources = document.getElementById('include-sources-checkbox');
    #downloadButton = document.getElementById('download-all-btn');
    #parts;
    #onError;
    #generation = null;

    constructor({ parts, onReset, onError }) {
        this.#parts = parts;
        this.#onError = onError;
        this.#downloadButton.addEventListener('click', () => this.#downloadArchive());
        document.getElementById('reset-btn').addEventListener('click', onReset);
    }

    show(generation, outputLanguage) {
        this.#generation = generation;
        this.#parts.generatedFiles.render(generation.files, outputLanguage);
        this.#parts.dependencyCard.render(generation.runtimeDependency);
        this.#parts.librarySources.render(generation.libraryFiles);
        this.#section.style.display = 'block';
        this.#section.scrollIntoView({ behavior: 'smooth' });
    }

    hide() {
        this.#section.style.display = 'none';
    }

    async #downloadArchive() {
        if (typeof JSZip === 'undefined') {
            this.#onError(new Error('failed to load JSZip'));
            return;
        }
        const originalText = this.#downloadButton.textContent;
        this.#downloadButton.disabled = true;
        this.#downloadButton.textContent = 'Packaging...';
        try {
            saveFile(this.#generation.archiveName, await this.#toZip());
        } catch (error) {
            this.#onError(error);
        } finally {
            this.#downloadButton.disabled = false;
            this.#downloadButton.textContent = originalText;
        }
    }

    #toZip() {
        const zip = new JSZip();
        const entries = this.#generation.archiveEntries({ includeLibrarySources: this.#includeSources.checked });
        entries.forEach(({ path, content }) => zip.file(path, content));
        return zip.generateAsync({ type: 'blob' });
    }
}
