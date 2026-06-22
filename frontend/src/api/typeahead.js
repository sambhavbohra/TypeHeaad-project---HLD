const BASE = ''  // empty = use Vite proxy; set to 'http://localhost:8080' if running standalone

export async function fetchSuggestions(prefix) {
  const res = await fetch(`${BASE}/suggest?q=${encodeURIComponent(prefix)}`)
  if (!res.ok) throw new Error('Suggest failed')
  return res.json()
}

export async function submitSearch(query) {
  const res = await fetch(`${BASE}/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query }),
  })
  if (!res.ok) throw new Error('Search failed')
  return res.json()
}

export async function fetchTrending() {
  const res = await fetch(`${BASE}/trending`)
  if (!res.ok) throw new Error('Trending failed')
  return res.json()
}

export async function fetchCacheDebug(prefix) {
  const res = await fetch(`${BASE}/cache/debug?prefix=${encodeURIComponent(prefix)}`)
  if (!res.ok) throw new Error('Cache debug failed')
  return res.json()
}
