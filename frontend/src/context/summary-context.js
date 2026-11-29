import { createContext, useContext } from 'react'

/**
 * The dashboard shares the summary it has already loaded, so the sidebar can show
 * counts without asking the server again.
 */
export const SummaryContext = createContext({ summary: null, publish: () => {} })

export const useSummary = () => useContext(SummaryContext)
