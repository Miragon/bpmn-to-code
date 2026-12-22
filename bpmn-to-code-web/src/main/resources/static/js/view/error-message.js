export class ErrorMessage {
    #element = document.getElementById('error-message');

    show(message) {
        this.#element.textContent = message;
        this.#element.style.display = 'block';
        this.#element.scrollIntoView({ behavior: 'smooth' });
    }

    hide() {
        this.#element.style.display = 'none';
    }
}
