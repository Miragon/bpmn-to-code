const ENTITIES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };

class Markup {
    #text;

    constructor(text) {
        this.#text = text;
    }

    toString() {
        return this.#text;
    }
}

function toMarkup(value) {
    if (Array.isArray(value)) return value.map(item => toMarkup(item)).join('');
    if (value instanceof Markup) return value.toString();
    return String(value).replace(/[&<>"']/g, character => ENTITIES[character]);
}

/**
 * The only way to build markup: every interpolated value is escaped unless it comes from this tag itself.
 */
export function html(strings, ...values) {
    return new Markup(String.raw({ raw: strings }, ...values.map(value => toMarkup(value))));
}

/**
 * The only place that writes markup into the page, so nothing unescaped gets there.
 */
export function render(element, markup) {
    if (!(markup instanceof Markup)) throw new TypeError('render takes only markup built with the html tag');
    element.innerHTML = markup.toString();
}
