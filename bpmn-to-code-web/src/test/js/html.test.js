import assert from 'node:assert/strict';
import { test } from 'node:test';
import { html, render } from '../../main/resources/static/js/dom/html.js';

test('escapes every interpolated value, quotes included', () => {
    const fileName = `<b>rider's "bike" & more</b>.bpmn`;

    assert.equal(
        html`<i title="${fileName}"></i>`.toString(),
        '<i title="&lt;b&gt;rider&#39;s &quot;bike&quot; &amp; more&lt;/b&gt;.bpmn"></i>',
    );
});

test('keeps nested markup and joins lists', () => {
    const items = ['a', '<'].map(text => html`<li>${text}</li>`);

    assert.equal(html`<ul>${items}</ul>`.toString(), '<ul><li>a</li><li>&lt;</li></ul>');
});

test('renders nothing but markup built with the tag', () => {
    const element = {};

    render(element, html`<b>bike</b>`);

    assert.equal(element.innerHTML, '<b>bike</b>');
    assert.throws(() => render(element, '<b>bike</b>'), TypeError);
});
