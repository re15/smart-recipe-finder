import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Alert from '../components/Alert.jsx';
import { encodeRef, minutesLabel } from '../format.js';

export default function MyRecipesPage() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState(null);
  useEffect(() => { api('/api/my-recipes').then(setItems).catch(setError); }, []);
  return (
    <div className="stack-lg">
      <div className="page-head">
        <div><h1>My recipes</h1><p className="muted small">Your own recipes are matched against your kitchen in every search.</p></div>
        <Link to="/my-recipes/new" className="btn btn-primary">+ Add a recipe</Link>
      </div>
      <Alert error={error} />
      {items && items.length === 0 && <div className="card empty"><p className="muted">Add family favourites or recipes from cookbooks.</p></div>}
      {items && items.length > 0 && (
        <div className="card table-card">
          <table className="table">
            <thead><tr><th>Recipe</th><th>Category</th><th>Time</th><th className="num">Ingredients</th></tr></thead>
            <tbody>
              {items.map((r) => (
                <tr key={r.ref}>
                  <td><Link to={`/recipes/${encodeRef(r.ref)}`} className="strong">{r.title}</Link>{r.area && <span className="muted small"> · {r.area}</span>}</td>
                  <td className="small">{r.category || '—'}</td>
                  <td className="small nowrap">{minutesLabel(r)}</td>
                  <td className="num">{r.ingredients.length}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
