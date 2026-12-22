const FIT_ATTEMPTS = 5;
const FIT_RETRY_MILLIS = 100;
const ZOOM_MARGIN = 0.92;

export class DiagramPreview {
    #container = document.getElementById('bpmn-viewer-container');
    #viewer = null;

    hide() {
        this.#container.style.display = 'none';
    }

    async show(file) {
        const xml = await file.text();
        this.#viewer?.destroy();
        this.#container.style.display = 'block';
        const viewer = new BpmnJS({ container: '#bpmn-canvas' });
        this.#viewer = viewer;
        try {
            await viewer.importXML(xml);
        } catch (error) {
            console.error('Failed to import BPMN diagram:', error);
            if (this.#viewer === viewer) this.hide();
            return;
        }
        await fitIntoView(viewer.get('canvas'));
    }
}

async function fitIntoView(canvas, attemptsLeft = FIT_ATTEMPTS) {
    try {
        canvas.zoom('fit-viewport');
        canvas.zoom(canvas.zoom() * ZOOM_MARGIN);
    } catch (error) {
        if (attemptsLeft <= 1) {
            console.warn('Could not fit viewport, diagram rendered at default zoom', error);
            return;
        }
        await new Promise(resolve => setTimeout(resolve, FIT_RETRY_MILLIS));
        await fitIntoView(canvas, attemptsLeft - 1);
    }
}
