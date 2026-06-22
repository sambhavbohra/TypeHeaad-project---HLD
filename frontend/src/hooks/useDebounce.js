import { useState, useEffect } from 'react'

/**
 * Debounces a value — only updates after `delay` ms of no changes.
 * Used on search input to avoid firing an API call on every keystroke.
 */
export function useDebounce(value, delay = 150) {
  const [debounced, setDebounced] = useState(value)

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])

  return debounced
}
