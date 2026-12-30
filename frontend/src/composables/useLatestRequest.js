/**
 * For state that is filled by overlapping requests: only the latest one may write it.
 * Call the returned function when a request starts; it returns a check that stays true
 * until the next request starts.
 */
export function useLatestRequest() {
  let latest = 0
  return () => {
    const id = ++latest
    return () => id === latest
  }
}
