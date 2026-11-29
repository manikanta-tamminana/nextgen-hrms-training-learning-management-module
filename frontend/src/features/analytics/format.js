/** The server sends null when there is nothing to measure. */
export const percent = (value) => (value === null || value === undefined ? '—' : `${value}%`)
