import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import Alert from '../components/Alert.jsx';
import FieldError from '../components/FieldError.jsx';
import { encodeRef } from '../format.js';

const EMPTY = { title: '', category: '', area: '', minutes: '', servings: '', imageUrl: '', sourceUrl: '', instructions: '',
  ingredients: [{ name: '', measure: '' }, { name: '', measure: '' }, { name: '', measure: '' }] };

export default function MyRecipeEditorPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [form, setForm] = useState(EMPTY);
  const [meta, setMeta] = useState({ categories: [], areas: [] });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api('/api/recipes/meta').then(setMeta).catch(() => {});
    if (id) {
      api(`/api/my-recipes/${id}`).then((r) => setForm({
        title: r.title, category: r.category || '', area: r.area || '', minutes: r.minutesEstimated ? '' : String(r.minutes),
        servings: r.servings ? String(r.servings) : '', imageUrl: r.thumbUrl || '', sourceUrl: r.sourceUrl || '',
        instructions: r.steps.join('\n'), ingredients: r.ingredients.map((i) => ({ name: i.name, measure: i.measure || '' })),
      })).catch(setError);
    }
  }, [id]);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const setLine = (i, k) => (e) => setForm({ ...form, ingredients: form.ingredients.map((l, n) => (n === i ? { ...l, [k]: e.target.value } : l)) });
  const addLine = () => setForm({ ...form, ingredients: [...form.ingredients, { name: '', measure: '' }] });
  const removeLine = (i) => setForm({ ...form, ingredients: form.ingredients.filter((_, n) => n !== i) });

  const save = async (e) => {
    e.preventDefault();
    setBusy(true); setError(null);
    const body = { ...form, minutes: form.minutes ? Number(form.minutes) : null, servings: form.servings ? Number(form.servings) : null,
      ingredients: form.ingredients.filter((l) => l.name.trim()) };
    try {
      const saved = await api(id ? `/api/my-recipes/${id}` : '/api/my-recipes', { method: id ? 'PUT' : 'POST', body });
      navigate(`/recipes/${encodeRef(saved.ref)}`);
    } catch (err) { setError(err); } finally { setBusy(false); }
  };

  return (
    <form className="stack-lg narrow" onSubmit={save}>
      <div><Link to="/my-recipes" className="small">← My recipes</Link><h1>{id ? 'Edit recipe' : 'Add a recipe'}</h1></div>
      <Alert error={error && !Object.keys(error.fieldErrors || {}).length ? error : null} />
      <section className="card stack">
        <label>Title<input value={form.title} onChange={set('title')} required maxLength={200} placeholder="e.g. Grandma's lentil soup" />
          <FieldError error={error} field="title" /></label>
        <div className="grid-4">
          <label>Category<input value={form.category} onChange={set('category')} list="cats" maxLength={60} />
            <datalist id="cats">{meta.categories.map((c) => <option key={c} value={c} />)}</datalist></label>
          <label>Cuisine<input value={form.area} onChange={set('area')} list="areas" maxLength={60} />
            <datalist id="areas">{meta.areas.map((c) => <option key={c} value={c} />)}</datalist></label>
          <label>Minutes<input type="number" min="1" max="2880" value={form.minutes} onChange={set('minutes')} placeholder="Estimate" />
            <FieldError error={error} field="minutes" /></label>
          <label>Serves<input type="number" min="1" max="100" value={form.servings} onChange={set('servings')} /></label>
        </div>
      </section>
      <section className="card stack">
        <div className="row-between"><h2 className="h3">Ingredients</h2><FieldError error={error} field="ingredients" /></div>
        {form.ingredients.map((l, i) => (
          <div key={i} className="ing-row">
            <input value={l.name} onChange={setLine(i, 'name')} placeholder="Ingredient" aria-label={`Ingredient ${i + 1}`} maxLength={100} />
            <input value={l.measure} onChange={setLine(i, 'measure')} placeholder="Amount, e.g. 200g" aria-label={`Amount ${i + 1}`} maxLength={100} />
            <button type="button" className="btn-icon" onClick={() => removeLine(i)} aria-label={`Remove ingredient ${i + 1}`}>×</button>
          </div>
        ))}
        <button type="button" className="btn btn-small align-start" onClick={addLine} disabled={form.ingredients.length >= 40}>+ Ingredient</button>
      </section>
      <section className="card stack">
        <label>Method <span className="muted small">(one step per line; cooking times like "simmer for 20 minutes" help estimate the total)</span>
          <textarea rows={8} value={form.instructions} onChange={set('instructions')} maxLength={20000} /></label>
        <div className="grid-2">
          <label>Photo URL<input type="url" value={form.imageUrl} onChange={set('imageUrl')} placeholder="https://…" /><FieldError error={error} field="imageUrl" /></label>
          <label>Source URL<input type="url" value={form.sourceUrl} onChange={set('sourceUrl')} placeholder="https://…" /><FieldError error={error} field="sourceUrl" /></label>
        </div>
      </section>
      <div className="row-end"><button className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : 'Save recipe'}</button></div>
    </form>
  );
}
