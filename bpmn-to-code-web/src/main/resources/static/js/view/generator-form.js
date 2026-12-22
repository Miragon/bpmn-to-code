const JVM_LANGUAGES = ['KOTLIN', 'JAVA'];

export class GeneratorForm {
    #section = document.getElementById('config-section');
    #processEngine = document.getElementById('process-engine');
    #outputLanguage = document.getElementById('output-language');
    #submitButton = document.getElementById('generate-btn');

    constructor({ onSubmit }) {
        document.getElementById('config-form').addEventListener('submit', event => {
            event.preventDefault();
            onSubmit();
        });
        this.#outputLanguage.addEventListener('change', () => this.#updateLibrarySourcesToggle());
    }

    get config() {
        return { processEngine: this.#processEngine.value, outputLanguage: this.#outputLanguage.value };
    }

    show() {
        this.#section.style.display = 'block';
    }

    hide() {
        this.#section.style.display = 'none';
    }

    scrollIntoView() {
        this.#section.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    selectEngine(processEngine) {
        this.#processEngine.value = processEngine;
    }

    setBusy(isBusy) {
        this.#submitButton.disabled = isBusy;
    }

    /**
     * The library sources are the JVM `bpmn-to-code-runtime`; C# and TypeScript have runtime packages of their own,
     * so the toggle has nothing to offer there.
     */
    #updateLibrarySourcesToggle() {
        const isJvmLanguage = JVM_LANGUAGES.includes(this.#outputLanguage.value);
        document.querySelector('.include-sources-toggle').style.display = isJvmLanguage ? '' : 'none';
    }
}
