import { codeFile, highlightCodeIn } from '../dom/code-file.js';
import { html, render } from '../dom/html.js';

export class LibrarySources {
    #panel = document.getElementById('library-sources-panel');
    #content = document.getElementById('library-sources-content');

    render(files) {
        this.#panel.style.display = files.length > 0 ? 'block' : 'none';
        render(this.#content, html`${files.map(({ fileName, content }) => codeFile({
            title: fileName,
            meta: 'io.miragon.bpmn.runtime',
            content,
            highlightClass: 'kotlin',
        }))}`);
        highlightCodeIn(this.#content);
    }
}
