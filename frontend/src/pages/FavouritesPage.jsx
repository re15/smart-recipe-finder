import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import Alert from '../components/Alert.jsx';
import RecipeCard, { toggleFavourite } from '../components/RecipeCard.jsx';

export default function FavouritesPage() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState(null);
  useEffect(() => { api('/api/favourites').then(setItems).catch(setError); }, []);
  const remove = async (recipe) => {
    try { await toggleFavourite(api, recipe); setItems(items.filter((r) => r.ref !== recipe.ref)); } catch (err) { setError(err); }
  };
  return (
    <div className="stack-lg">
      <div className="page-head"><div><h1>Favourites</h1>
        <p className="muted small">A copy of each recipe is saved, so these work even if the recipe service is down.</p></div></div>
      <Alert error={error} />
      {items && items.length === 0 && <div className="card empty"><p className="muted">No favourites yet. Tap ♡ on a recipe to save it.</p><Link to="/" className="btn btn-primary">Find recipes</Link></div>}
      {items && items.length > 0 && <div className="recipe-grid">{items.map((r) => <RecipeCard key={r.ref} recipe={r} onToggleFavourite={remove} />)}</div>}
    </div>
  );
}
