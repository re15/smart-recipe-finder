import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import Alert from '../components/Alert.jsx';
import { encodeRef, minutesLabel, thumb } from '../format.js';

export default function RecipePage() {
  const { ref } = useParams();
  const navigate = useNavigate();
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  const [message, setMessage] = useState(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(() => new Set());

  useEffect(() => {
    setData(null); setError(null); setMessage(null); setDone(new Set());
    api(`/api/recipes/${encodeRef(ref)}`).then(setData).catch(setError);
  }, [ref]);

  if (error && !data) return <Alert error={error} />;
  if (!data) return <div className="page-loading">Loading…</div>;
  const r = data.recipe;
  const mine = r.source === 'MINE';

  const toggleFav = async () => {
    try {
      await api(`/api/favourites/${encodeRef(r.ref)}`, { method: data.favourite ? 'DELETE' : 'PUT' });
      setData({ ...data, favourite: !data.favourite });
    } catch (err) { setError(err); }
  };
  const toShopping = async (names) => {
    setBusy(true); setError(null); setMessage(null);
    try {
      await api('/api/shopping/from-recipe', { method: 'POST', body: { ref: r.ref, ingredients: names } });
      setMessage(<>Added to your <Link to="/shopping">shopping list</Link>.</>);
    } catch (err) { setError(err); } finally { setBusy(false); }
  };
  const remove = async () => {
    if (!window.confirm(`Delete "${r.title}"?`)) return;
    await api(`/api/my-recipes/${r.ref.slice(5)}`, { method: 'DELETE' });
    navigate('/my-recipes');
  };
  const toggleStep = (i) => { const next = new Set(done); if (next.has(i)) next.delete(i); else next.add(i); setDone(next); };

  return (
    <div className="stack-lg">
      {data.fromSavedCopy && <Alert kind="warning">The recipe service is unavailable, so this is the copy saved with your favourite.</Alert>}
      <div className="recipe-hero">
        {r.thumbUrl ? <img src={thumb(r.thumbUrl, 'large') || r.thumbUrl} onError={(e) => { e.currentTarget.src = r.thumbUrl; }} alt={r.title} className="hero-img" />
          : <div className="hero-img hero-empty" aria-hidden="true">🍽️</div>}
        <div className="stack">
          <Link to="/" className="small">← Find recipes</Link>
          <h1>{r.title}</h1>
          <div className="recipe-meta big">
            <span title={r.minutesEstimated ? 'Estimated from the method' : ''}>⏱ {minutesLabel(r)}</span>
            {r.category && <span>{r.category}</span>}
            {r.area && <span>{r.area}</span>}
            {r.servings && <span>Serves {r.servings}</span>}
            {mine && <span className="badge">My recipe</span>}
          </div>
          {r.tags?.length > 0 && <div className="row wrap">{r.tags.map((t) => <span key={t} className="tag">{t}</span>)}</div>}
          <div className="have-summary">
            <strong>{data.haveCount}</strong> of {data.ingredients.length} ingredients in your kitchen
            {data.missingCount > 0 ? `, ${data.missingCount} to buy` : ', nothing to buy'}
          </div>
          <div className="row wrap">
            <button className={`btn ${data.favourite ? 'btn-primary' : ''}`} onClick={toggleFav} aria-pressed={data.favourite}>
              {data.favourite ? '♥ Saved' : '♡ Save'}
            </button>
            {data.missingCount > 0 && <button className="btn" disabled={busy} onClick={() => toShopping(undefined)}>🛒 Add missing to shopping list</button>}
            {mine && <Link className="btn" to={`/my-recipes/${r.ref.slice(5)}/edit`}>Edit</Link>}
            {mine && <button className="btn btn-danger-ghost" onClick={remove}>Delete</button>}
          </div>
          <Alert error={error} />
          {message && <Alert kind="success">{message}</Alert>}
        </div>
      </div>

      <div className="grid-recipe">
        <section className="card">
          <h2 className="h3">Ingredients</h2>
          <ul className="ingredients">
            {data.ingredients.map((i, idx) => (
              <li key={`${i.name}-${idx}`} className={i.have ? 'have' : 'missing'}>
                <span className="ing-mark" aria-hidden="true">{i.have ? '✓' : '○'}</span>
                <div className="grow">
                  <div><span className="strong">{i.name}</span>{i.measure && <span className="muted"> · {i.measure}</span>}
                    <span className="sr-only">{i.have ? ' (you have this)' : ' (missing)'}</span></div>
                  {!i.have && i.substitutes.length > 0 && (
                    <div className="subs small">
                      Or use: {i.substitutes.map((s, n) => <span key={s.use}>{n > 0 && '; '}<strong>{s.use}</strong> <span className="muted">({s.note})</span></span>)}
                    </div>
                  )}
                </div>
                {!i.have && <button className="btn btn-ghost btn-small" disabled={busy} onClick={() => toShopping([i.name])} aria-label={`Add ${i.name} to shopping list`}>+ List</button>}
              </li>
            ))}
          </ul>
        </section>
        <section className="card">
          <h2 className="h3">Method</h2>
          {r.steps.length === 0 ? <p className="muted">No instructions.</p> : (
            <ol className="steps">
              {r.steps.map((s, i) => (
                <li key={i} className={done.has(i) ? 'done' : ''}>
                  <button className="step-num" onClick={() => toggleStep(i)} aria-pressed={done.has(i)} aria-label={`Step ${i + 1}: mark ${done.has(i) ? 'not done' : 'done'}`}>
                    {done.has(i) ? '✓' : i + 1}
                  </button>
                  <p>{s}</p>
                </li>
              ))}
            </ol>
          )}
          <div className="row wrap small">
            {r.youtubeUrl && <a href={r.youtubeUrl} target="_blank" rel="noreferrer">▶ Video on YouTube</a>}
            {r.sourceUrl && <a href={r.sourceUrl} target="_blank" rel="noreferrer">Original recipe ↗</a>}
          </div>
        </section>
      </div>
    </div>
  );
}
