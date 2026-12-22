import { html, render } from './html.js';
import { checkIcon, copyIcon } from './icons.js';

const CONFIRMATION_MILLIS = 2000;

export async function copyWithFeedback(button, text) {
    await navigator.clipboard.writeText(text);
    render(button, html`${checkIcon} Copied!`);
    setTimeout(() => {
        render(button, html`${copyIcon} Copy`);
    }, CONFIRMATION_MILLIS);
}
