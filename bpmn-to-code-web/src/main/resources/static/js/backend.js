import { Generation } from './model/generation.js';

export async function fetchConfiguration() {
    const response = await fetch('/api/config');
    return response.json();
}

export async function fetchExample(fileName) {
    const response = await fetch(`/examples/${fileName}`);
    if (!response.ok) throw new Error('Failed to fetch sample');
    return new File([await response.text()], fileName, { type: 'application/xml' });
}

export async function generate(files, config) {
    const encodedFiles = await Promise.all(files.map(async file => ({ fileName: file.name, content: await toBase64(file) })));
    const response = await fetch('/api/generate', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ files: encodedFiles, config }),
    });
    const result = await response.json();
    if (!result.success) throw new Error(result.error || 'Unknown error occurred');
    return new Generation(result);
}

function toBase64(file) {
    return new Promise((resolve, reject) => {
        const reader = new FileReader();
        reader.addEventListener('load', () => resolve(reader.result.split(',')[1]));
        reader.addEventListener('error', () => reject(reader.error));
        reader.readAsDataURL(file);
    });
}
