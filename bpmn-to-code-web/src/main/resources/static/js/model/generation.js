import { RuntimeDependency } from './runtime-dependency.js';

const LIBRARY_SOURCE_FOLDER = 'io/miragon/bpmn/runtime';

/**
 * The result of one successful call to the generator.
 */
export class Generation {
    constructor({ files, libraryFiles, runtimeDependency }) {
        this.files = files;
        this.libraryFiles = libraryFiles ?? [];
        this.runtimeDependency = runtimeDependency ? new RuntimeDependency(runtimeDependency) : null;
        Object.freeze(this);
    }

    get archiveName() {
        return `${this.files[0]?.processId || 'bpmn-to-code'}.zip`;
    }

    archiveEntries({ includeLibrarySources }) {
        const entries = this.files.map(({ fileName, content }) => ({ path: fileName, content }));
        if (this.runtimeDependency) entries.push({ path: 'README.md', content: this.runtimeDependency.toReadme() });
        if (includeLibrarySources) entries.push(...this.#librarySourceEntries());
        return entries;
    }

    #librarySourceEntries() {
        return this.libraryFiles.map(({ fileName, content }) => ({ path: `${LIBRARY_SOURCE_FOLDER}/${fileName}`, content }));
    }
}
