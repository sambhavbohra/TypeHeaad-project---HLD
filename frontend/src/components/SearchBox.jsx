import React, { useState, useRef, useEffect, useCallback } from 'react'
import { useDebounce } from '../hooks/useDebounce'
import { fetchSuggestions, submitSearch } from '../api/typeahead'
import SuggestionDropdown from './SuggestionDropdown'

/**
 * SearchBox
 * - Debounced input (150ms) → calls /suggest
 * - Keyboard navigation: ArrowUp/Down, Enter, Escape
 * - On submit: calls /search (POST) and notifies parent via onSearch
 */
export default function SearchBox({ onSearch, showDebug, onPrefixChange, externalQuery }) {
  const [query, setQuery]               = useState('')
  const [suggestions, setSuggestions]   = useState([])
  const [selectedIdx, setSelectedIdx]   = useState(-1)
  const [isOpen, setIsOpen]             = useState(false)
  const [cacheHit, setCacheHit]         = useState(false)
  const [cacheNode, setCacheNode]        = useState('')
  const [latencyMs, setLatencyMs]       = useState(0)
  const [isLoading, setIsLoading]       = useState(false)

  const inputRef = useRef(null)
  const debouncedQuery = useDebounce(query, 150)

  // Sync externally-set query (from example chips)
  useEffect(() => {
    if (externalQuery !== undefined && externalQuery !== query) {
      setQuery(externalQuery)
      onPrefixChange?.(externalQuery)
      inputRef.current?.focus()
    }
  }, [externalQuery])

  // Fetch suggestions whenever debounced query changes
  useEffect(() => {
    if (debouncedQuery.trim() === '') {
      setSuggestions([])
      setIsOpen(false)
      return
    }
    setIsLoading(true)
    fetchSuggestions(debouncedQuery)
      .then(data => {
        setSuggestions(data.suggestions || [])
        setCacheHit(data.cacheHit)
        setCacheNode(data.cacheNode || '')
        setLatencyMs(data.latencyMs || 0)
        setIsOpen((data.suggestions || []).length > 0)
        setSelectedIdx(-1)
      })
      .catch(() => {
        setSuggestions([])
        setIsOpen(false)
      })
      .finally(() => setIsLoading(false))
  }, [debouncedQuery])

  const handleSubmit = useCallback(async (q) => {
    const term = (q || query).trim()
    if (!term) return
    setQuery(term)
    setIsOpen(false)
    setSuggestions([])
    try {
      await submitSearch(term)
      onSearch?.(term)
    } catch (e) {
      console.error('Search failed', e)
    }
  }, [query, onSearch])

  const handleKeyDown = (e) => {
    if (!isOpen) return
    switch (e.key) {
      case 'ArrowDown':
        e.preventDefault()
        setSelectedIdx(i => Math.min(i + 1, suggestions.length - 1))
        break
      case 'ArrowUp':
        e.preventDefault()
        setSelectedIdx(i => Math.max(i - 1, -1))
        break
      case 'Enter':
        e.preventDefault()
        if (selectedIdx >= 0 && selectedIdx < suggestions.length) {
          handleSubmit(suggestions[selectedIdx].query)
        } else {
          handleSubmit(query)
        }
        break
      case 'Escape':
        setIsOpen(false)
        setSelectedIdx(-1)
        break
    }
  }

  const handleClear = () => {
    setQuery('')
    setSuggestions([])
    setIsOpen(false)
    onPrefixChange?.('')
    inputRef.current?.focus()
  }

  return (
    <div className="relative w-full">
      {/* Input wrapper */}
      <div className="relative flex items-center">
        {/* Search icon */}
        <svg className="absolute left-4 w-5 h-5 text-textDim pointer-events-none z-10"
             fill="none" stroke="currentColor" viewBox="0 0 24 24">
          <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
                d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/>
        </svg>

        <input
          ref={inputRef}
          id="search-input"
          type="text"
          className="search-input"
          placeholder="Search anything..."
          value={query}
          onChange={e => { setQuery(e.target.value); onPrefixChange?.(e.target.value) }}
          onKeyDown={handleKeyDown}
          onFocus={() => suggestions.length > 0 && setIsOpen(true)}
          onBlur={() => setTimeout(() => setIsOpen(false), 150)}
          autoComplete="off"
          aria-label="Search"
          aria-autocomplete="list"
          aria-expanded={isOpen}
        />

        {/* Loading spinner / Clear button */}
        <div className="absolute right-4 flex items-center gap-2">
          {isLoading && (
            <svg className="w-4 h-4 text-accent animate-spin" fill="none" viewBox="0 0 24 24">
              <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4"/>
              <path className="opacity-75" fill="currentColor"
                    d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"/>
            </svg>
          )}
          {query && !isLoading && (
            <button onClick={handleClear} id="clear-btn"
                    className="w-5 h-5 text-textDim hover:text-textPrimary transition-colors"
                    aria-label="Clear search">
              <svg fill="none" stroke="currentColor" viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2}
                      d="M6 18L18 6M6 6l12 12"/>
              </svg>
            </button>
          )}
        </div>
      </div>

      {/* Suggestions dropdown */}
      {isOpen && (
        <SuggestionDropdown
          suggestions={suggestions}
          prefix={query}
          selectedIndex={selectedIdx}
          onSelect={handleSubmit}
          cacheHit={cacheHit}
          cacheNode={cacheNode}
          latencyMs={latencyMs}
          showDebug={showDebug}
        />
      )}
    </div>
  )
}
