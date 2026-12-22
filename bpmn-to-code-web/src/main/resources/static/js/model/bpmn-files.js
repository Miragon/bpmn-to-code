/**
 * The BPMN files the user picked, each file name once, and which of them is selected.
 */
export class BpmnFiles {
    #files = [];
    #selectedIndex = 0;

    get all() {
        return [...this.#files];
    }

    get isEmpty() {
        return this.#files.length === 0;
    }

    get selected() {
        return this.#files[this.#selectedIndex];
    }

    add(newFiles) {
        for (const file of newFiles) {
            if (!this.#files.some(({ name }) => name === file.name)) this.#files.push(file);
        }
    }

    replaceWith(file) {
        this.#files = [file];
        this.#selectedIndex = 0;
    }

    select(file) {
        this.#selectedIndex = this.#files.indexOf(file);
    }

    remove(file) {
        this.#files = this.#files.filter(candidate => candidate !== file);
        this.#selectedIndex = Math.max(0, Math.min(this.#selectedIndex, this.#files.length - 1));
    }
}
