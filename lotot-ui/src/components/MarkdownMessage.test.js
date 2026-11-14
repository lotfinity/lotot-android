import test from 'node:test';
import assert from 'node:assert/strict';
import React from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { createServer } from 'vite';

test('AI message markdown renders safely after splitting components into modules', async () => {
  const vite = await createServer({server:{middlewareMode:true},appType:'custom',logLevel:'silent'});
  try {
    const { MarkdownMessage } = await vite.ssrLoadModule('/src/components/MarkdownMessage.jsx');
    const html = renderToStaticMarkup(React.createElement(MarkdownMessage, { text: '**Warning**: inspect `P0102` and <script>evil</script>' }));
    assert.match(html, /<strong>Warning<\/strong>/);
    assert.match(html, /<code dir="ltr">P0102<\/code>/);
    assert.doesNotMatch(html, /<script>/);
    assert.match(html, /&lt;script&gt;/);
  } finally { await vite.close(); }
});
