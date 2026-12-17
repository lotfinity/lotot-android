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

test('external links use safe schemes, and scan cards use structured events only',async()=>{
 const vite=await createServer({server:{middlewareMode:true},appType:'custom',logLevel:'silent'});
 try {
 const {ChatLinks,ResultCards}=await vite.ssrLoadModule('/src/components/ChatExtras.jsx');
 const html=renderToStaticMarkup(React.createElement(ChatLinks,{text:'Phone 036 93 83 83 https://www.google.com/maps/search/?query=Setif javascript:evil() https://bad@host'}));
 assert.match(html,/Open Maps/);assert.match(html,/tel:036938383/);assert.doesNotMatch(html,/javascript:|bad@host/);
 const render=phase=>renderToStaticMarkup(React.createElement(ResultCards,{events:[{tool:'scan_dtcs',phase,evidence:{dtcs:[{code:'P0401',status:'confirmed'}]}}]}));
 assert.match(render('completed'),/P0401/);assert.doesNotMatch(render('failed'),/P0401/);
 }finally{await vite.close();}
});
