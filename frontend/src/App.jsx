import React, { useState } from 'react'
import { Lightbulb, Search } from 'lucide-react'
import SearchBox from './components/SearchBox'
import TrendingPanel from './components/TrendingPanel'
import CacheDebugPanel from './components/CacheDebugPanel'

const EXAMPLE_QUERIES = ['199', '200', '192', '161', '14 years', '188', '1923', '2006']

export default function App() {
  const [lastSearch, setLastSearch]       = useState(null)
  const [searchHistory, setSearchHistory] = useState([])
  const [showDebug, setShowDebug]         = useState(true)
  const [currentPrefix, setCurrentPrefix] = useState('')
  const [externalQuery, setExternalQuery] = useState('')

  const handleSearch = (query) => {
    setLastSearch(query)
    setSearchHistory(h => [query, ...h.filter(q => q !== query)].slice(0, 5))
  }

  const handleExampleClick = (q) => {
    setExternalQuery(q)
    setCurrentPrefix(q)
  }

  return (
    <div className="min-h-screen bg-background">
      {/* Ambient gradient blobs */}
      <div className="fixed inset-0 overflow-hidden pointer-events-none">
        <div className="absolute top-[-20%] left-[10%] w-[600px] h-[600px] rounded-full opacity-[0.06]"
             style={{background: 'radial-gradient(circle, #7c3aed, transparent 70%)'}}/>
        <div className="absolute bottom-[-10%] right-[5%] w-[500px] h-[500px] rounded-full opacity-[0.05]"
             style={{background: 'radial-gradient(circle, #3b82f6, transparent 70%)'}}/>
      </div>

      {/* Main layout */}
      <div className="relative z-10 max-w-6xl mx-auto px-6 py-10">
        {/* Header */}
        <header className="text-center mb-10">
          <div className="flex items-center justify-center gap-3 mb-3">
            <div className="w-10 h-10 rounded-xl flex items-center justify-center shadow-lg"
                 style={{background: 'linear-gradient(135deg, #7c3aed, #3b82f6)'}}>
              <Search className="w-5 h-5 text-white" strokeWidth={2.5} />
            </div>
            <h1 className="text-3xl font-bold gradient-text">QuerySearch</h1>
          </div>
          <p className="text-textDim text-sm max-w-md mx-auto">
            Intelligent search typeahead · Trie index · Consistent hashing cache · Live trending
          </p>
        </header>

        {/* Two-column layout */}
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6 items-start">

          {/* Left: Search + Debug */}
          <div className="lg:col-span-2 flex flex-col gap-4">
            {/* Search box */}
            <div>
              <SearchBox
                onSearch={handleSearch}
                showDebug={showDebug}
                onPrefixChange={setCurrentPrefix}
                externalQuery={externalQuery}
              />
              {/* Example search chips */}
              <div className="flex flex-col gap-1 mt-2">
                <div className="flex items-center gap-2 flex-wrap">
                  <Lightbulb className="w-3.5 h-3.5 text-yellow-400 flex-shrink-0" />
                  <span className="text-[11px] text-textDim font-medium">Try these queries</span>
                  <span className="text-[10px] text-textDim">(dataset: 100K Wikipedia article titles)</span>
                </div>
                <div className="flex items-center gap-2 flex-wrap">
                  {EXAMPLE_QUERIES.map(q => (
                    <button
                      key={q}
                      onClick={() => handleExampleClick(q)}
                      className="badge badge-purple text-xs hover:opacity-80 transition-opacity cursor-pointer"
                    >
                      {q}
                    </button>
                  ))}
                </div>
              </div>
            </div>

            {/* Recent searches */}
            {searchHistory.length > 0 && (
              <div className="glass-card px-4 py-3 animate-fade-in">
                <p className="text-[10px] font-semibold text-textDim uppercase tracking-widest mb-2">
                  Recent Searches
                </p>
                <div className="flex flex-wrap gap-2">
                  {searchHistory.map(q => (
                    <span key={q}
                          className="badge badge-purple text-xs cursor-default">
                      {q}
                    </span>
                  ))}
                </div>
              </div>
            )}

            {/* Cache debug toggle */}
            <div className="flex items-center justify-between px-1">
              <p className="text-xs text-textDim">Developer Mode</p>
              <button
                id="dev-mode-toggle"
                onClick={() => setShowDebug(d => !d)}
                className={`relative inline-flex h-5 w-9 items-center rounded-full transition-colors
                  ${showDebug ? 'bg-accent' : 'bg-surfaceHigh'}`}
              >
                <span className={`inline-block h-3 w-3 transform rounded-full bg-white transition-transform
                  ${showDebug ? 'translate-x-5' : 'translate-x-1'}`}/>
              </button>
            </div>

            {/* Cache debug panel */}
            {showDebug && <CacheDebugPanel prefix={currentPrefix}/>}

            {/* Architecture chips */}
            <div className="glass-card p-4">
              <p className="text-[10px] font-semibold text-textDim uppercase tracking-widest mb-3">
                Architecture
              </p>
              <div className="flex flex-wrap gap-2">
                {[
                  { label: 'Trie Index',        color: 'badge-purple' },
                  { label: 'Consistent Hashing', color: 'badge-purple' },
                  { label: 'TTL Cache',          color: 'badge-purple' },
                  { label: 'Batch Writes',       color: 'badge-trending' },
                  { label: 'Sliding Window',     color: 'badge-trending' },
                  { label: 'H2 DB',              color: 'badge-hit' },
                  { label: '150 Virtual Nodes',  color: 'badge-hit' },
                  { label: 'α·total + β·recent', color: 'badge-miss' },
                ].map(({ label, color }) => (
                  <span key={label} className={`badge ${color} text-xs`}>{label}</span>
                ))}
              </div>
            </div>
          </div>

          {/* Right: Trending */}
          <div className="lg:col-span-1">
            <TrendingPanel lastSearch={lastSearch}/>
          </div>
        </div>

        {/* Footer */}
        <footer className="mt-12 text-center text-[11px] text-textDim space-y-1">
          <p>QuerySearch · High-Level Design Assignment · Spring Boot + React + Tailwind</p>
          <p className="font-mono">p95 target: &lt;100ms · Cache TTL: 300s · Batch flush: 5s</p>
        </footer>
      </div>
    </div>
  )
}
