const BPMN_EXTENSION = '.bpmn';

export class UploadArea {
    #area = document.getElementById('upload-area');
    #onFiles;

    constructor({ onFiles }) {
        this.#onFiles = onFiles;
        this.#listenToFileInput();
        this.#listenToDragAndDrop();
    }

    #listenToFileInput() {
        const input = document.getElementById('file-input');
        input.addEventListener('change', () => {
            this.#onFiles([...input.files]);
            input.value = '';
        });
    }

    #listenToDragAndDrop() {
        this.#area.addEventListener('dragover', event => {
            event.preventDefault();
            this.#area.classList.add('drag-over');
        });
        this.#area.addEventListener('dragleave', () => this.#area.classList.remove('drag-over'));
        this.#area.addEventListener('drop', event => {
            event.preventDefault();
            this.#area.classList.remove('drag-over');
            const bpmnFiles = [...event.dataTransfer.files].filter(({ name }) => name.endsWith(BPMN_EXTENSION));
            if (bpmnFiles.length > 0) this.#onFiles(bpmnFiles);
        });
    }
}
