import { fetchConfiguration, fetchExample, generate } from './backend.js';
import { BpmnFiles } from './model/bpmn-files.js';
import { DependencyCard } from './view/dependency-card.js';
import { DiagramPreview } from './view/diagram-preview.js';
import { ErrorMessage } from './view/error-message.js';
import { FileList } from './view/file-list.js';
import { GeneratedFiles } from './view/generated-files.js';
import { GeneratorForm } from './view/generator-form.js';
import { LibrarySources } from './view/library-sources.js';
import { Results } from './view/results.js';
import { renderLegalLinks, renderVersion } from './view/site-links.js';
import { UploadArea } from './view/upload-area.js';

const bpmnFiles = new BpmnFiles();

const loading = document.getElementById('loading');
const errorMessage = new ErrorMessage();
const diagramPreview = new DiagramPreview();
const fileList = new FileList({ onSelect: selectFile, onRemove: removeFile });
const form = new GeneratorForm({ onSubmit: generateCode });
const results = new Results({
    parts: {
        generatedFiles: new GeneratedFiles({ onError: failedTo('copy to clipboard') }),
        dependencyCard: new DependencyCard({ onError: failedTo('copy to clipboard') }),
        librarySources: new LibrarySources(),
    },
    onReset: reset,
    onError: failedTo('build zip'),
});

new UploadArea({ onFiles: addFiles });
document.querySelectorAll('.sample-btn').forEach(button => button.addEventListener('click', () => loadSample(button)));
showConfiguration();

function failedTo(action) {
    return error => {
        console.error(`Failed to ${action}:`, error);
        errorMessage.show(`Failed to ${action}: ${error.message}`);
    };
}

function addFiles(files) {
    bpmnFiles.add(files);
    showFiles();
}

function selectFile(file) {
    bpmnFiles.select(file);
    showFiles();
}

function removeFile(file) {
    bpmnFiles.remove(file);
    showFiles();
}

function showFiles() {
    fileList.render(bpmnFiles.all, bpmnFiles.selected);
    if (bpmnFiles.isEmpty) {
        form.hide();
        results.hide();
        diagramPreview.hide();
        return;
    }
    form.show();
    diagramPreview.show(bpmnFiles.selected);
}

async function loadSample(button) {
    const originalText = button.textContent;
    button.disabled = true;
    button.textContent = 'Loading...';
    try {
        bpmnFiles.replaceWith(await fetchExample(button.dataset.sampleFile));
        showFiles();
        form.selectEngine(button.dataset.sampleEngine);
    } catch (error) {
        failedTo('load sample')(error);
    } finally {
        button.disabled = false;
        button.textContent = originalText;
    }
}

async function generateCode() {
    const { config } = form;
    results.hide();
    errorMessage.hide();
    loading.style.display = 'block';
    form.setBusy(true);
    try {
        results.show(await generate(bpmnFiles.all, config), config.outputLanguage);
    } catch (error) {
        failedTo('generate')(error);
    } finally {
        loading.style.display = 'none';
        form.setBusy(false);
    }
}

function reset() {
    results.hide();
    errorMessage.hide();
    form.scrollIntoView();
}

async function showConfiguration() {
    try {
        const { version, legalLinks } = await fetchConfiguration();
        renderVersion(version);
        if (legalLinks) renderLegalLinks(legalLinks);
    } catch (error) {
        console.error('Failed to load configuration:', error);
    }
}
