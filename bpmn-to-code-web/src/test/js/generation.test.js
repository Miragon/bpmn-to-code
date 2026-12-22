import assert from 'node:assert/strict';
import { test } from 'node:test';
import { Generation } from '../../main/resources/static/js/model/generation.js';

const processApi = { fileName: 'BikeLeasingProcessApi.kt', processId: 'bike-leasing', content: 'object BikeLeasingProcessApi' };
const librarySource = { fileName: 'BpmnElement.kt', content: 'class BpmnElement' };

function dependencyNamed(name) {
    return { name, version: '6.0.0', importedFrom: 'runtime', snippets: [{ label: 'Install', code: `add ${name}` }] };
}

function readmeFor(packageName) {
    return new Generation({ files: [processApi], runtimeDependency: dependencyNamed(packageName) }).runtimeDependency.toReadme();
}

test('names the archive after the first process', () => {
    assert.equal(new Generation({ files: [processApi] }).archiveName, 'bike-leasing.zip');
    assert.equal(new Generation({ files: [{ ...processApi, processId: null }] }).archiveName, 'bpmn-to-code.zip');
});

test('packs the library sources only when asked to', () => {
    const generation = new Generation({ files: [processApi], libraryFiles: [librarySource], runtimeDependency: dependencyNamed('runtime') });
    const pathsWith = options => generation.archiveEntries(options).map(({ path }) => path);

    assert.deepEqual(pathsWith({ includeLibrarySources: false }), ['BikeLeasingProcessApi.kt', 'README.md']);
    assert.deepEqual(pathsWith({ includeLibrarySources: true }), [
        'BikeLeasingProcessApi.kt',
        'README.md',
        'io/miragon/bpmn/runtime/BpmnElement.kt',
    ]);
});

test('the readme says when the runtime package is not published yet', () => {
    assert.match(readmeFor('@miragon/bpmn-to-code-runtime'), /experimental and not published yet/);
    assert.doesNotMatch(readmeFor('io.miragon:bpmn-to-code-runtime'), /not published yet/);
});
