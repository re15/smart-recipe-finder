import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import Alert from './Alert.jsx';

/** The pantry: chips you can remove, an input with TheMealDB ingredient suggestions. */
export default function Kitchen({ items, setItems }) {
  const { user, setUser } = useAuth();
  const [input, setInput] = useState('');
  const [suggestions, setSuggestions] = useState([]);
  const [error, setError] = useState(null);

  useEffect(() => {
    const last = input.split(',').pop().trim();
    if (last.length < 2) { setSuggestions([]); return undefined; }
    const t = setTimeout(() => api(`/api/ingredients?q=${encodeURIComponent(last)}`).then(setSuggestions).catch(() => setSuggestions([])), 200);
    return () => clearTimeout(t);
  }, [input]);

  const add = async (e) => {
    e.preventDefault();
    if (!input.trim()) return;
    setError(null);
    try { setItems(await api('/api/pantry', { method: 'POST', body: { names: input } })); setInput(''); } catch (err) { setError(err); }
  };
  const remove = async (item) => {
    setItems(items.filter((i) => i.id !== item.id));
    try { await api(`/api/pantry/${item.id}`, { method: 'DELETE' }); } catch (err) { setError(err); }
  };
  const clear = async () => {
    if (!window.confirm('Remove everything from your kitchen?')) return;
    await api('/api/pantry', { method: 'DELETE' });
    setItems([]);
  };
  const staples = async (e) => setUser(await api('/api/auth/me', { method: 'PATCH', body: { assumeStaples: e.target.checked } }));

  return (
    <section className="card stack kitchen">
      <div className="row-between">
        <h2 className="h3">My kitchen <span className="muted small">({items.length})</span></h2>
        {items.length > 0 && <button className="btn btn-ghost btn-small" onClick={clear}>Clear</button>}
      </div>
      <form onSubmit={add} className="row">
        <input className="grow" value={input} onChange={(e) => setInput(e.target.value)} list="ingredient-suggestions"
               placeholder="Add ingredients, e.g. chicken, rice" aria-label="Add ingredients" maxLength={500} />
        <datalist id="ingredient-suggestions">
          {suggestions.map((s) => <option key={s} value={input.includes(',') ? `${input.slice(0, input.lastIndexOf(',') + 1)} ${s}` : s} />)}
        </datalist>
        <button className="btn btn-primary btn-small">Add</button>
      </form>
      <Alert error={error} />
      {items.length === 0
        ? <p className="muted small">Add what you have at home, separated by commas. The more you add, the better the matches.</p>
        : (
          <ul className="chips">
            {items.map((i) => (
              <li key={i.id} className="chip">{i.name}
                <button onClick={() => remove(i)} aria-label={`Remove ${i.name}`}>×</button>
              </li>
            ))}
          </ul>
        )}
      <label className="checkbox small">
        <input type="checkbox" checked={user.assumeStaples} onChange={staples} />
        <span>I always have salt, pepper, oil and water</span>
      </label>
    </section>
  );
}
