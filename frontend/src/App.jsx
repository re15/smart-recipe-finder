import { Link, Navigate, NavLink, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth.jsx';
import AuthPage from './pages/AuthPage.jsx';
import FavouritesPage from './pages/FavouritesPage.jsx';
import FinderPage from './pages/FinderPage.jsx';
import MyRecipeEditorPage from './pages/MyRecipeEditorPage.jsx';
import MyRecipesPage from './pages/MyRecipesPage.jsx';
import RecipePage from './pages/RecipePage.jsx';
import ShoppingPage from './pages/ShoppingPage.jsx';

function RequireAuth({ children }) {
  const { user, loading } = useAuth();
  const location = useLocation();
  if (loading) return <div className="page-loading">Loading…</div>;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  return children;
}

function NavBar() {
  const { user, logout } = useAuth();
  return (
    <header className="navbar">
      <Link to="/" className="brand"><span className="brand-mark">●</span> Smart Recipe Finder</Link>
      {user && (
        <>
          <nav className="nav-links">
            <NavLink to="/" end>Find recipes</NavLink>
            <NavLink to="/favourites">Favourites</NavLink>
            <NavLink to="/my-recipes">My recipes</NavLink>
            <NavLink to="/shopping">Shopping list</NavLink>
          </nav>
          <nav className="nav-right">
            <span className="small muted">{user.displayName}</span>
            <button className="btn btn-ghost btn-small" onClick={logout}>Log out</button>
          </nav>
        </>
      )}
    </header>
  );
}

export default function App() {
  const page = (el) => <RequireAuth>{el}</RequireAuth>;
  const { pathname } = useLocation();
  return (
    <>
      <NavBar />
      <main className={`container${pathname === '/' ? ' container-wide' : ''}`}>
        <Routes>
          <Route path="/login" element={<AuthPage mode="login" />} />
          <Route path="/register" element={<AuthPage mode="register" />} />
          <Route path="/" element={page(<FinderPage />)} />
          <Route path="/recipes/:ref" element={page(<RecipePage />)} />
          <Route path="/favourites" element={page(<FavouritesPage />)} />
          <Route path="/my-recipes" element={page(<MyRecipesPage />)} />
          <Route path="/my-recipes/new" element={page(<MyRecipeEditorPage />)} />
          <Route path="/my-recipes/:id/edit" element={page(<MyRecipeEditorPage />)} />
          <Route path="/shopping" element={page(<ShoppingPage />)} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer className="footer">
        Smart Recipe Finder · Spring Boot + React portfolio project · Recipes and photos from <a href="https://www.themealdb.com" target="_blank" rel="noreferrer">TheMealDB</a>
      </footer>
    </>
  );
}
