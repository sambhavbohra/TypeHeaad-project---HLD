import React from 'react'

/**
 * Renders a single suggestion with prefix highlighting.
 * The first `prefixLen` characters are rendered bold/white;
 * the rest is rendered in a muted gray.
 */
function HighlightedQuery({ query, prefixLen }) {
  if (!prefixLen || prefixLen >= query.length) {
    return <span className="text-textPrimary font-medium">{query}</span>
  }
  return (
    <>
      <span className="text-textPrimary font-semibold">{query.slice(0, prefixLen)}</span>
      <span className="text-textMuted font-normal">{query.slice(prefixLen)}</span>
    </>
  )
}

/**
 * SuggestionDropdown
 * Props:
 *  - suggestions: SuggestionItem[]
 *  - prefix: string (for highlighting)
 *  - selectedIndex: number
 *  - onSelect(query): void
 *  - cacheHit: boolean
 *  - cacheNode: string
 *  - latencyMs: number
 *  - showDebug: boolean
 */
export default function SuggestionDropdown({
  suggestions,
  prefix,
  selectedIndex,
  onSelect,
  cacheHit,
  cacheNode,
  latencyMs,
  showDebug,
}) {
  if (!suggestions || suggestions.length === 0) return null

  return (
    <div className="glass-card mt-2 overflow-hidden animate-slide-down shadow-deep">
      {/* Suggestion list */}
      <ul className="py-2 px-2" role="listbox" aria-label="Search suggestions">
        {suggestions.map((item, idx) => (
          <li
            key={item.query}
            role="option"
            aria-selected={idx === selectedIndex}
            className={`suggestion-row ${idx === selectedIndex ? 'selected' : ''}`}
            onMouseDown={(e) => { e.preventDefault(); onSelect(item.query) }}
          >
            {/* Search icon */}
            <svg className="w-4 h-4 text-textDim flex-shrink-0" fill="none" stroke="currentColor" viewBox="0 0 24 24">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
                    d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/>
            </svg>

            {/* Query text */}
            <span className="flex-1 text-sm truncate">
              <HighlightedQuery query={item.query} prefixLen={prefix.length}/>
            </span>

            {/* Count badge */}
            {item.totalCount > 1000 && (
              <span className="badge badge-purple text-xs flex-shrink-0">
                {item.totalCount >= 1_000_000
                  ? `${(item.totalCount / 1_000_000).toFixed(1)}M`
                  : `${(item.totalCount / 1000).toFixed(0)}K`}
              </span>
            )}

            {/* Trending badge if recent activity */}
            {item.recentCount > 0 && (
              <span className="badge badge-trending text-xs flex-shrink-0">🔥</span>
            )}
          </li>
        ))}
      </ul>

      {/* Cache debug bar */}
      {showDebug && (
        <div className="stats-bar">
          <span className={`badge ${cacheHit ? 'badge-hit' : 'badge-miss'}`}>
            {cacheHit ? '✓ HIT' : '✗ MISS'}
          </span>
          <span className="text-textDim font-mono">{cacheNode}</span>
          <span className="text-textDim">·</span>
          <span className="text-textDim">{latencyMs}ms</span>
        </div>
      )}
    </div>
  )
}
