/** TheMealDB serves smaller copies of each photo at /medium and /small. */
export function thumb(url, size = 'medium') {
  if (!url) return null;
  return url.includes('themealdb.com/images/') ? `${url}/${size}` : url;
}

export const minutesLabel = (r) => {
  const m = r.minutes;
  const text = m >= 60 ? `${Math.floor(m / 60)} h${m % 60 ? ` ${m % 60} min` : ''}` : `${m} min`;
  return r.minutesEstimated ? `≈ ${text}` : text;
};

export const encodeRef = (ref) => encodeURIComponent(ref);
