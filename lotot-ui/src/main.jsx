import { App } from './App.jsx';
import IconShowcase from './icons/IconShowcase.jsx';
import { createRoot } from 'react-dom/client';
import './styles.css';

export const root = createRoot(document.getElementById('root'));

if (new URLSearchParams(window.location.search).get('icons') === '1') {
  root.render(<IconShowcase />);
} else {
  root.render(<App />);
}
