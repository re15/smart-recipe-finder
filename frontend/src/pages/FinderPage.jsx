import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, qs } from '../api.js';
import Alert from '../components/Alert.jsx';
import Kitchen from '../components/Kitchen.jsx';
import RecipeCard, { toggleFavourite } from '../components/RecipeCard.jsx';
import { encodeRef, thumb } from '../format.js';

const MODES = [
  { value: 'PANTRY', label: 'From my kitchen' },
  { value: 'NAME', label: 'By name' },
  { value: 'CATEGORY', label: 'Category' },
  { value: 'AREA', label: 'Cuisine' },
];

export default function FinderPage() {
  const [pantry, setPantry] = useState(null);
  const [meta, setMeta] = useState({ categories: [], areas: [] });
  const [recent, setRecent] = useState([]);
  const [mode, setMode] = useState('PANTRY');
  const [q, setQ] = useState('');
  const [filters, setFilters] = useState({ maxMinutes: '', maxMissing: '', category: '', area: '' });
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    api('/api/pantry').then(setPantry).catch(setError);
    api('/api/recipes/meta').then(setMeta).catch(() => {});
    api('/api/recipes/recent?limit=8').then(setRecent).catch(() => {});
  }, []);

  const search = useCallback(async () => {
    if (mode === 'PANTRY' && pantry && pantry.length === 0) { setResult(null); return; }
    if (mode !== 'PANTRY' && !q.trim()) { setResult(null); return; }
    setLoading(true);
    setError(null);
    try {
      setResult(await api(`/api/recipes/search?${qs({ mode, q: mode === 'PANTRY' ? '' : q, ...filters })}`));
    } catch (err) {
      setError(err);
      setResult(null);
    } finally {
      setLoading(false);
    }
  }, [mode, q, filters, pantry]);

  // Pantry searches run automatically when the kitchen or filters change; others on submit or pick.
  useEffect(() => {
    if (pantry === null) return undefined;
    if (mode === 'PANTRY' || mode === 'CATEGORY' || mode === 'AREA') {
      const t = setTimeout(search, 250);
      return () => clearTimeout(t);
    }
    return undefined;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [pantry, mode, filters, mode === 'NAME' ? null : q]);

  const setFilter = (k) => (e) => setFilters({ ...filters, [k]: e.target.value });
  const fav = async (recipe) => {
    try {
      const updated = await toggleFavourite(api, recipe);
      setResult({ ...result, recipes: result.recipes.map((r) => (r.ref === updated.ref ? updated : r)) });
    } catch (err) { setError(err); }
  };

  return (
    <div className="finder">
      <aside className="finder-side">
        {pantry && <Kitchen items={pantry} setItems={setPantry} />}
        {recent.length > 0 && (
          <section className="card stack">
            <h2 className="h3">Recently viewed</h2>
            <ul className="recent">
              {recent.map((r) => (
                <li key={r.ref}>
                  <Link to={`/recipes/${encodeRef(r.ref)}`} className="recent-item">
                    {r.thumbUrl ? <img src={thumb(r.thumbUrl, 'small')} alt="" /> : <span className="recent-empty" aria-hidden="true">🍽️</span>}
                    <span className="small">{r.title}</span>
                  </Link>
                </li>
              ))}
            </ul>
          </section>
        )}
      </aside>

      <section className="stack-lg">
        <div className="stack">
          <h1>{mode === 'PANTRY' ? 'What can I cook?' : 'Find a recipe'}</h1>
          <div className="segmented" role="tablist" aria-label="Search by">
            {MODES.map((m) => (
              <button key={m.value} role="tab" aria-selected={mode === m.value} className={mode === m.value ? 'active' : ''}
                      onClick={() => { setMode(m.value); setQ(''); setResult(null); }}>{m.label}</button>
            ))}
          </div>
          <div className="card filters">
            {mode === 'NAME' && (
              <form className="row grow" onSubmit={(e) => { e.preventDefault(); search(); }}>
                <input type="search" className="grow" placeholder="e.g. curry, lasagne, pancakes" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Dish name" />
                <button className="btn btn-primary btn-small">Search</button>
              </form>
            )}
            {mode === 'CATEGORY' && (
              <select value={q} onChange={(e) => setQ(e.target.value)} aria-label="Category">
                <option value="">Choose a category…</option>
                {meta.categories.map((c) => <option key={c}>{c}</option>)}
              </select>
            )}
            {mode === 'AREA' && (
              <select value={q} onChange={(e) => setQ(e.target.value)} aria-label="Cuisine">
                <option value="">Choose a cuisine…</option>
                {meta.areas.map((c) => <option key={c}>{c}</option>)}
              </select>
            )}
            <select value={filters.maxMinutes} onChange={setFilter('maxMinutes')} aria-label="Cooking time">
              <option value="">Any time</option>
              {[20, 30, 45, 60, 90].map((m) => <option key={m} value={m}>Up to {m} min</option>)}
            </select>
            <select value={filters.maxMissing} onChange={setFilter('maxMissing')} aria-label="Missing ingredients">
              <option value="">Any missing</option>
              <option value="0">Nothing to buy</option>
              {[1, 2, 3, 5].map((m) => <option key={m} value={m}>At most {m} missing</option>)}
            </select>
            {mode !== 'CATEGORY' && (
              <select value={filters.category} onChange={setFilter('category')} aria-label="Category filter">
                <option value="">All categories</option>
                {meta.categories.map((c) => <option key={c}>{c}</option>)}
              </select>
            )}
            {mode !== 'AREA' && (
              <select value={filters.area} onChange={setFilter('area')} aria-label="Cuisine filter">
                <option value="">All cuisines</option>
                {meta.areas.map((c) => <option key={c}>{c}</option>)}
              </select>
            )}
          </div>
        </div>

        <Alert error={error} />
        {result?.warnings.map((w) => <Alert key={w} kind="warning">{w}</Alert>)}
        {mode === 'PANTRY' && pantry?.length === 0 && (
          <div className="card empty"><p className="lead">Start by adding a few ingredients you have at home.</p>
            <p className="muted small">Try: chicken, rice, garlic, onion, tomatoes, eggs</p></div>
        )}
        {loading && <p className="muted" aria-live="polite">Looking through recipes…</p>}
        {!loading && result && (
          <>
            <p className="muted small" aria-live="polite">
              {result.recipes.length} recipe{result.recipes.length === 1 ? '' : 's'}
              {mode === 'PANTRY' ? ', fewest missing ingredients first' : ''}. Times marked ≈ are estimated from the method.
            </p>
            {result.recipes.length === 0
              ? <div className="card empty"><p className="muted">No recipes match. Try removing a filter{mode === 'PANTRY' ? ' or adding more ingredients' : ''}.</p></div>
              : <div className="recipe-grid">{result.recipes.map((r) => <RecipeCard key={r.ref} recipe={r} onToggleFavourite={fav} />)}</div>}
          </>
        )}
      </section>
    </div>
  );
}
