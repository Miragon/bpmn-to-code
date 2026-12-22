const BPMN_EXTENSION = '.bpmn';

export function listenForUploads(onFiles) {
    listenToFileInput(onFiles);
    listenToDragAndDrop(onFiles);
}

function listenToFileInput(onFiles) {
    const input = document.getElementById('file-input');
    input.addEventListener('change', () => {
        onFiles([...input.files]);
        input.value = '';
    });
}

function listenToDragAndDrop(onFiles) {
    const area = document.getElementById('upload-area');
    area.addEventListener('dragover', event => {
        event.preventDefault();
        area.classList.add('drag-over');
    });
    area.addEventListener('dragleave', () => area.classList.remove('drag-over'));
    area.addEventListener('drop', event => {
        event.preventDefault();
        area.classList.remove('drag-over');
        const bpmnFiles = [...event.dataTransfer.files].filter(({ name }) => name.endsWith(BPMN_EXTENSION));
        if (bpmnFiles.length > 0) onFiles(bpmnFiles);
    });
}
