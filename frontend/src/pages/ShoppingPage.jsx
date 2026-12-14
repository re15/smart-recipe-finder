import { useEffect, useMemo, useState } from 'react';
import { api } from '../api.js';
import Alert from '../components/Alert.jsx';

export default function ShoppingPage() {
  const [items, setItems] = useState(null);
  const [form, setForm] = useState({ name: '', measure: '' });
  const [error, setError] = useState(null);
  const [message, setMessage] = useState(null);

  useEffect(() => { api('/api/shopping').then(setItems).catch(setError); }, []);

  const aisles = useMemo(() => {
    const groups = [];
    (items || []).forEach((i) => {
      let g = groups.find((x) => x.aisle === i.aisle);
      if (!g) { g = { aisle: i.aisle, items: [] }; groups.push(g); }
      g.items.push(i);
    });
    return groups;
  }, [items]);
  const checked = items?.filter((i) => i.checked).length || 0;

  const run = async (fn) => { setError(null); setMessage(null); try { await fn(); } catch (e) { setError(e); } };
  const add = (e) => { e.preventDefault(); run(async () => { setItems(await api('/api/shopping', { method: 'POST', body: form })); setForm({ name: '', measure: '' }); }); };
  const toggle = (item) => run(async () => {
    setItems(items.map((i) => (i.id === item.id ? { ...i, checked: !i.checked } : i)));
    await api(`/api/shopping/${item.id}`, { method: 'PATCH', body: { checked: !item.checked } });
  });
  const remove = (item) => run(async () => { await api(`/api/shopping/${item.id}`, { method: 'DELETE' }); setItems(items.filter((i) => i.id !== item.id)); });
  const toPantry = () => run(async () => {
    const r = await api('/api/shopping/checked-to-pantry', { method: 'POST' });
    setItems(await api('/api/shopping'));
    setMessage(`Moved ${r.moved} item${r.moved === 1 ? '' : 's'} to your kitchen.`);
  });
  const clearChecked = () => run(async () => { await api('/api/shopping/checked', { method: 'DELETE' }); setItems(items.filter((i) => !i.checked)); });
  const copy = () => run(async () => {
    const text = aisles.map((g) => `${g.aisle}\n${g.items.filter((i) => !i.checked).map((i) => `- ${i.name}${i.measures ? ` (${i.measures})` : ''}`).join('\n')}`)
      .filter((s) => s.includes('- ')).join('\n\n');
    await navigator.clipboard.writeText(text);
    setMessage('Copied to the clipboard.');
  });

  return (
    <div className="stack-lg narrow">
      <div className="page-head">
        <div><h1>Shopping list</h1><p className="muted small">Grouped by aisle. The same ingredient from different recipes is merged into one line.</p></div>
        {items?.length > 0 && <button className="btn btn-small" onClick={copy}>Copy as text</button>}
      </div>
      <form className="card row" onSubmit={add}>
        <input className="grow" value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Add an item" aria-label="Item" required maxLength={100} />
        <input value={form.measure} onChange={(e) => setForm({ ...form, measure: e.target.value })} placeholder="Amount" aria-label="Amount" maxLength={100} style={{ width: 140 }} />
        <button className="btn btn-primary btn-small">Add</button>
      </form>
      <Alert error={error} />
      {message && <Alert kind="success">{message}</Alert>}
      {items && items.length === 0 && <div className="card empty"><p className="muted">Your list is empty. Add missing ingredients from any recipe.</p></div>}
      {aisles.map((g) => (
        <section key={g.aisle} className="card aisle">
          <h2 className="aisle-title">{g.aisle}</h2>
          <ul className="list">
            {g.items.map((i) => (
              <li key={i.id} className={`list-row shop-item${i.checked ? ' checked' : ''}`}>
                <label className="checkbox grow">
                  <input type="checkbox" checked={i.checked} onChange={() => toggle(i)} />
                  <span><span className="strong">{i.name}</span>{i.measures && <span className="muted"> · {i.measures}</span>}
                    {i.forRecipes && <span className="block muted small">for {i.forRecipes}</span>}</span>
                </label>
                <button className="btn-icon" onClick={() => remove(i)} aria-label={`Remove ${i.name}`}>×</button>
              </li>
            ))}
          </ul>
        </section>
      ))}
      {checked > 0 && (
        <div className="card row-between sticky-bar">
          <span className="small"><strong>{checked}</strong> bought</span>
          <div className="row">
            <button className="btn btn-small" onClick={clearChecked}>Remove bought</button>
            <button className="btn btn-primary btn-small" onClick={toPantry}>Move to my kitchen</button>
          </div>
        </div>
      )}
    </div>
  );
}
