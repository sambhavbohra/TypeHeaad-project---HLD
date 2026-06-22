import React, { useState, useEffect } from 'react'
import { CheckCircle, XCircle, ChevronDown } from 'lucide-react'
import { fetchCacheDebug } from '../api/typeahead'

export default function CacheDebugPanel({ prefix }) {
  const [data, setData]     = useState(null)
  const [open, setOpen]     = useState(false)
  const [loading, setLoading] = useState(false)

  useEffect(() => {
    if (!open) return
    setLoading(true)
    fetchCacheDebug(prefix || '')
      .then(setData)
      .catch(console.error)
      .finally(() => setLoading(false))
  }, [prefix, open])

  return (
    <div className="glass-card overflow-hidden">
      {/* Toggle header */}
      <button
        id="cache-debug-toggle"
        onClick={() => setOpen(o => !o)}
        className="w-full flex items-center justify-between px-4 py-3
                   hover:bg-surfaceHigh transition-colors"
      >
        <div className="flex items-center gap-2">
          <svg className="w-4 h-4 text-accentBlue" fill="none" stroke="currentColor" viewBox="0 0 24 24">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
                  d="M19 11H5m14 0a2 2 0 012 2v6a2 2 0 01-2 2H5a2 2 0 01-2-2v-6a2 2 0 012-2m14 0V9a2 2 0 00-2-2M5 11V9a2 2 0 012-2m0 0V5a2 2 0 012-2h6a2 2 0 012 2v2M7 7h10"/>
          </svg>
          <span className="text-sm font-medium text-textMuted">Cache Debug</span>
          <span className="text-xs text-textDim">
            (consistent hash routing · which node serves your prefix · HIT/MISS · TTL · node stats)
          </span>
        </div>
        <ChevronDown className={`w-4 h-4 text-textDim transition-transform ${open ? 'rotate-180' : ''}`} />
      </button>

      {/* Debug content */}
      {open && (
        <div className="px-4 pb-4 animate-slide-down">
          {/* Query context banner */}
          <div className="mb-3 px-3 py-2 rounded-lg bg-surfaceHigh border border-border flex items-center gap-2">
            <span className="text-[10px] font-semibold text-textDim uppercase tracking-widest">Showing cache info for prefix</span>
            <span className="font-mono text-sm font-bold text-accentBlue">
              {prefix ? `"${prefix}"` : '""'}
            </span>
            <span className="text-[10px] text-textDim ml-auto">
              {prefix ? `${prefix.length} char${prefix.length !== 1 ? 's' : ''} typed` : 'empty prefix → global trending'}
            </span>
          </div>

          {loading ? (
            <div className="h-20 flex items-center justify-center">
              <svg className="w-5 h-5 text-accent animate-spin" fill="none" viewBox="0 0 24 24">
                <circle className="opacity-25" cx="12" cy="12" r="10"
                        stroke="currentColor" strokeWidth="4"/>
                <path className="opacity-75" fill="currentColor"
                      d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
              </svg>
            </div>
          ) : data ? (
            <div className="flex flex-col gap-3 mt-1">
              {/* Key info */}
              <div className="grid grid-cols-2 gap-2 text-xs">
                <div className="bg-surfaceHigh rounded-lg p-2.5">
                  <p className="text-textDim mb-0.5">Cache Node</p>
                  <p className="font-mono text-accentBlue font-medium">{data.cacheNode}</p>
                </div>
                <div className="bg-surfaceHigh rounded-lg p-2.5">
                  <p className="text-textDim mb-0.5">Ring Position</p>
                  <p className="font-mono text-textMuted">{data.ringPosition}</p>
                </div>
                <div className="bg-surfaceHigh rounded-lg p-2.5">
                  <p className="text-textDim mb-0.5">Status</p>
                  <span className={`badge ${data.hit ? 'badge-hit' : 'badge-miss'} text-xs flex items-center gap-1`}>
                    {data.hit
                      ? <><CheckCircle className="w-3 h-3" /> HIT</>
                      : <><XCircle className="w-3 h-3" /> MISS</>}
                  </span>
                </div>
                <div className="bg-surfaceHigh rounded-lg p-2.5">
                  <p className="text-textDim mb-0.5">TTL Remaining</p>
                  <p className="font-mono text-textMuted">
                    {data.hit ? `${Math.round(data.ttlRemainingMs / 1000)}s` : '—'}
                  </p>
                </div>
              </div>

              {/* Node stats */}
              <div className="bg-surfaceHigh rounded-lg p-3">
                <p className="text-[10px] font-semibold text-textDim uppercase tracking-widest mb-2">
                  Node Stats
                </p>
                <div className="flex flex-col gap-1 text-xs font-mono">
                  <div className="flex justify-between">
                    <span className="text-textDim">Hits</span>
                    <span className="text-success">{data.nodeStats?.hits ?? '—'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-textDim">Misses</span>
                    <span className="text-danger">{data.nodeStats?.misses ?? '—'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-textDim">Hit Rate</span>
                    <span className="text-accent font-semibold">{data.nodeStats?.hitRate ?? '—'}</span>
                  </div>
                  <div className="flex justify-between">
                    <span className="text-textDim">Cache Size</span>
                    <span className="text-textMuted">{data.nodeStats?.cacheSize ?? '—'} keys</span>
                  </div>
                </div>
              </div>

              {/* All nodes */}
              {data.allStats?.nodes && (
                <div>
                  <p className="text-[10px] font-semibold text-textDim uppercase tracking-widest mb-2">
                    All Nodes
                  </p>
                  <div className="flex flex-col gap-1">
                    {data.allStats.nodes.map(n => (
                      <div key={n.node}
                           className={`flex items-center gap-2 text-xs px-2 py-1.5 rounded-lg
                             ${n.node === data.cacheNode ? 'bg-accent/10 border border-accent/20' : ''}`}>
                        <span className={`font-mono flex-1 ${n.node === data.cacheNode
                          ? 'text-accent font-medium' : 'text-textDim'}`}>{n.node}</span>
                        <span className="text-success">{n.hits}h</span>
                        <span className="text-danger">{n.misses}m</span>
                        <span className="text-accent font-semibold">{n.hitRate}</span>
                      </div>
                    ))}
                  </div>
                </div>
              )}
            </div>
          ) : (
            <p className="text-textDim text-xs py-2">No data. Start typing to populate cache.</p>
          )}
        </div>
      )}
    </div>
  )
}
