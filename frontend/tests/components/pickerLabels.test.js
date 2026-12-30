import { describe, it, expect, vi } from 'vitest'
import en from '@/lang/en.js'
import { iconCategories } from '@/utils/icon-registry'

// useTheme reads both while it is imported.
vi.stubGlobal('localStorage', { getItem: () => null, setItem: () => {} })
vi.stubGlobal('matchMedia', () => ({ matches: false }))
const { PALETTES } = await import('@/composables/useTheme')

/** Both label lists are looked up by a computed key, which i18nKeyParity cannot check. */
describe('labels with computed keys', () => {
  it('exist for every icon category and every palette', () => {
    expect(Object.keys(en.picker.icon.category)).toEqual(iconCategories.map((c) => c.key))
    expect(Object.keys(en.layout.palette)).toEqual(PALETTES.map((p) => p.value))
  })
})
