import React, { useState, useEffect, useCallback } from 'react'
import { Flame, RefreshCw, Medal } from 'lucide-react'
import { fetchTrending } from '../api/typeahead'

const REFRESH_INTERVAL = 30_000 // 30 seconds

export default function TrendingPanel({ lastSearch }) {
  const [trending, setTrending]   = useState([])
  const [stats, setStats]         = useState(null)
  const [loading, setLoading]     = useState(true)
  const [lastRefresh, setLastRefresh] = useState(null)

  const load = useCallback(() => {
    setLoading(true)
    fetchTrending()
      .then(data => {
        setTrending(data.trending || [])
        setStats({
          totalBuffered: data.totalBuffered,
          totalWritten:  data.totalWritten,
          hitRate:       data.cacheStats?.hitRate || 'N/A',
        })
        setLastRefresh(new Date())
      })
      .catch(console.error)
      .finally(() => setLoading(false))
  }, [])

  // Initial load + auto-refresh every 30s
  useEffect(() => { load() }, [load])
  useEffect(() => {
    const timer = setInterval(load, REFRESH_INTERVAL)
    return () => clearInterval(timer)
  }, [load])

  // Re-fetch when user searches (to reflect new trending)
  useEffect(() => {
    if (lastSearch) {
      setTimeout(load, 5500) // wait for batch flush (5s) + small buffer
    }
  }, [lastSearch, load])

  return (
    <div className="glass-card p-5 flex flex-col gap-4">
      {/* Header */}
      <div className="flex items-center justify-between">
        <div className="flex items-center gap-2">
          <Flame className="w-5 h-5 text-orange-400" />
          <h2 className="text-textPrimary font-semibold text-base">Trending Searches</h2>
        </div>
        <button
          id="refresh-trending-btn"
          onClick={load}
          className="text-textDim hover:text-accent transition-colors"
          title="Refresh trending"
        >
          <RefreshCw className={`w-4 h-4 ${loading ? 'animate-spin' : ''}`} />
        </button>
      </div>

      {/* Trending list */}
      {loading && trending.length === 0 ? (
        <div className="flex flex-col gap-2">
          {[...Array(8)].map((_, i) => (
            <div key={i} className="h-7 rounded-lg bg-surfaceHigh animate-pulse-soft"
                 style={{width: `${75 - i * 5}%`}}/>
          ))}
        </div>
      ) : (
        <ol className="flex flex-col gap-1">
          {trending.map((item, idx) => (
            <li key={item.query}
                className="flex items-center gap-3 py-1.5 px-2 rounded-lg
                           hover:bg-surfaceHigh transition-colors cursor-default group">
              {/* Rank */}
              <span className={`text-xs font-bold w-5 text-center flex-shrink-0 
                ${idx < 3 ? 'text-accent' : 'text-textDim'}`}>
                {idx + 1}
              </span>

              {/* Query */}
              <span className="text-sm text-textMuted group-hover:text-textPrimary
                               transition-colors flex-1 truncate">
                {item.query}
              </span>

              {/* Count badge */}
              <span className="badge badge-purple text-xs flex-shrink-0 opacity-0
                               group-hover:opacity-100 transition-opacity">
                {item.totalCount >= 1_000_000
                  ? `${(item.totalCount / 1_000_000).toFixed(1)}M`
                  : item.totalCount >= 1000
                    ? `${(item.totalCount / 1000).toFixed(0)}K`
                    : item.totalCount}
              </span>

              {/* Medal for top 3 */}
              {idx < 3 && (
                <Medal className={`w-3.5 h-3.5 flex-shrink-0 ${
                  idx === 0 ? 'text-yellow-400' : idx === 1 ? 'text-gray-400' : 'text-amber-600'
                }`} />
              )}
            </li>
          ))}
        </ol>
      )}

      {/* System metrics */}
      {stats && (
        <div className="border-t border-border pt-3 flex flex-col gap-1.5">
          <p className="text-[10px] font-semibold text-textDim uppercase tracking-widest">
            System Metrics
          </p>
          <div className="flex justify-between text-xs text-textDim">
            <span>Buffered writes</span>
            <span className="font-mono text-textMuted">{stats.totalBuffered}</span>
          </div>
          <div className="flex justify-between text-xs text-textDim">
            <span>DB writes</span>
            <span className="font-mono text-textMuted">{stats.totalWritten}</span>
          </div>
          <div className="flex justify-between text-xs text-textDim">
            <span>Cache hit rate</span>
            <span className={`font-mono font-semibold ${
              stats.hitRate !== 'N/A' && parseFloat(stats.hitRate) > 70
                ? 'text-success' : 'text-textMuted'
            }`}>{stats.hitRate}</span>
          </div>
          {lastRefresh && (
            <p className="text-[10px] text-textDim mt-1">
              Updated {lastRefresh.toLocaleTimeString()}
            </p>
          )}
        </div>
      )}
    </div>
  )
}
