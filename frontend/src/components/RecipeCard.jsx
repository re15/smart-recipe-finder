import { Link } from 'react-router-dom';
import { encodeRef, minutesLabel, thumb } from '../format.js';

/** Coverage = share of ingredients you have. Count and bar both shown, so it never relies on colour. */
export default function RecipeCard({ recipe, onToggleFavourite }) {
  const total = recipe.ingredientCount;
  const have = total - recipe.missing.length;
  return (
    <article className="recipe-card">
      <Link to={`/recipes/${encodeRef(recipe.ref)}`} className="recipe-card-link">
        <div className="recipe-img">
          {recipe.thumbUrl ? <img src={thumb(recipe.thumbUrl)} alt="" loading="lazy" /> : <div className="recipe-img-empty" aria-hidden="true">🍽️</div>}
          {recipe.source === 'MINE' && <span className="recipe-badge">My recipe</span>}
        </div>
        <div className="recipe-body">
          <h3 className="recipe-title">{recipe.title}</h3>
          <div className="recipe-meta">
            <span title={recipe.minutesEstimated ? 'Estimated from the method' : ''}>⏱ {minutesLabel(recipe)}</span>
            {recipe.category && <span>{recipe.category}</span>}
            {recipe.area && <span>{recipe.area}</span>}
          </div>
          <div className="coverage" aria-label={`You have ${have} of ${total} ingredients`}>
            <div className="coverage-track"><div className="coverage-bar" style={{ width: `${recipe.coverage}%` }} /></div>
            <span className="small"><strong>{have}</strong> of {total} ingredients</span>
          </div>
          {recipe.missing.length === 0
            ? <p className="small text-good">✓ You have everything</p>
            : <p className="small muted missing-line">Need: {recipe.missing.slice(0, 3).join(', ')}{recipe.missing.length > 3 ? ` +${recipe.missing.length - 3} more` : ''}</p>}
        </div>
      </Link>
      {onToggleFavourite && (
        <button className={`fav-btn${recipe.favourite ? ' on' : ''}`} onClick={() => onToggleFavourite(recipe)}
                aria-pressed={recipe.favourite} aria-label={recipe.favourite ? 'Remove from favourites' : 'Save to favourites'}>
          {recipe.favourite ? '♥' : '♡'}
        </button>
      )}
    </article>
  );
}

export async function toggleFavourite(api, recipe) {
  await api(`/api/favourites/${encodeRef(recipe.ref)}`, { method: recipe.favourite ? 'DELETE' : 'PUT' });
  return { ...recipe, favourite: !recipe.favourite };
}
