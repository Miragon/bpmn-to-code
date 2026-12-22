import assert from 'node:assert/strict';
import { test } from 'node:test';
import { BpmnFiles } from '../../main/resources/static/js/model/bpmn-files.js';

const bikeLeasing = { name: 'bike-leasing.bpmn' };
const repair = { name: "rider's-repair.bpmn" };

function filesWith(...files) {
    const bpmnFiles = new BpmnFiles();
    bpmnFiles.add(files);
    return bpmnFiles;
}

test('keeps every file name once', () => {
    assert.deepEqual(filesWith(bikeLeasing, { name: 'bike-leasing.bpmn' }).all, [bikeLeasing]);
});

test('selects the last file when the selected last one is removed', () => {
    const bpmnFiles = filesWith(bikeLeasing, repair);
    bpmnFiles.select(repair);

    bpmnFiles.remove(repair);

    assert.equal(bpmnFiles.selected, bikeLeasing);
});

test('is empty after the only file is removed and selects the next one added', () => {
    const bpmnFiles = filesWith(repair);

    bpmnFiles.remove(repair);
    assert.equal(bpmnFiles.isEmpty, true);

    bpmnFiles.add([bikeLeasing]);
    assert.equal(bpmnFiles.selected, bikeLeasing);
});
