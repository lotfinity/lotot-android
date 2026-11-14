import React from 'react';
import { renderBidiText } from '../i18n/BidiText.jsx';

export function renderInlineMarkdown(text, keyPrefix = 'inline') {
  const source = String(text || '');
  const tokenPattern = /(\*\*[^*]+\*\*|`[^`]+`|\*[^*\n]+\*)/g;
  const parts = source.split(tokenPattern).filter((part) => part !== '');
  return parts.map((part, index) => {
    const key = `${keyPrefix}-${index}`;
    if (part.startsWith('**') && part.endsWith('**')) return <strong key={key}>{renderBidiText(part.slice(2, -2), `${key}-strong`)}</strong>;
    if (part.startsWith('`') && part.endsWith('`')) return <code key={key} dir="ltr">{part.slice(1, -1)}</code>;
    if (part.startsWith('*') && part.endsWith('*')) return <em key={key}>{renderBidiText(part.slice(1, -1), `${key}-em`)}</em>;
    return <React.Fragment key={key}>{renderBidiText(part, key)}</React.Fragment>;
  });
}

export function MarkdownMessage({ text }) {
  const lines = String(text || '').replace(/\r/g, '').split('\n');
  const blocks = [];
  let paragraph = [];
  let list = [];
  let listType = null;

  const flushParagraph = () => {
    if (!paragraph.length) return;
    const value = paragraph.join(' ').trim();
    if (value) blocks.push(<p key={`p-${blocks.length}`}>{renderInlineMarkdown(value, `p-${blocks.length}`)}</p>);
    paragraph = [];
  };
  const flushList = () => {
    if (!list.length) return;
    const Tag = listType === 'ol' ? 'ol' : 'ul';
    blocks.push(<Tag key={`list-${blocks.length}`}>{list.map((item, index) => <li key={index}>{renderInlineMarkdown(item, `li-${blocks.length}-${index}`)}</li>)}</Tag>);
    list = [];
    listType = null;
  };

  lines.forEach((rawLine) => {
    const line = rawLine.trim();
    if (!line) { flushParagraph(); flushList(); return; }
    const heading = line.match(/^(#{1,3})\s+(.+)$/);
    if (heading) {
      flushParagraph(); flushList();
      const level = Math.min(3, heading[1].length);
      const Tag = `h${level + 2}`;
      blocks.push(<Tag key={`h-${blocks.length}`}>{renderInlineMarkdown(heading[2], `h-${blocks.length}`)}</Tag>);
      return;
    }
    const unordered = line.match(/^[-•]\s+(.+)$/);
    if (unordered) {
      flushParagraph();
      if (listType && listType !== 'ul') flushList();
      listType = 'ul'; list.push(unordered[1]); return;
    }
    const ordered = line.match(/^\d+[.)]\s+(.+)$/);
    if (ordered) {
      flushParagraph();
      if (listType && listType !== 'ol') flushList();
      listType = 'ol'; list.push(ordered[1]); return;
    }
    flushList();
    paragraph.push(line);
  });
  flushParagraph(); flushList();
  return <div className="ai-markdown">{blocks}</div>;
}
