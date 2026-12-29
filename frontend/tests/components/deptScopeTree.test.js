import { describe, it, expect } from 'vitest'
import { mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import DeptScopeTree from '@/components/shared/DeptScopeTree.vue'

/**
 * The CUSTOM data-scope picker shared by RoleEdit (role default) and UserEdit
 * (per-assignment scope). The backend expands every selected department to its
 * subtree, so the picker must show descendants as implied rather than select them,
 * and must surface selections that are no longer in the tree (disabled / deleted)
 * instead of silently writing them back.
 */
const i18n = createI18n({ legacy: false, locale: 'en', messages: { en: {} }, missingWarn: false, fallbackWarn: false })

const TREE = [
  { id: 'hq', name: 'HQ', code: 'HQ', children: [
    { id: 'tokyo', name: 'Tokyo', code: 'TK', children: [] },
    { id: 'osaka', name: 'Osaka', code: 'OS', children: [] }
  ] }
]

function mountTree(modelValue, props = {}) {
  return mount(DeptScopeTree, {
    props: { modelValue, tree: TREE, ...props },
    global: { plugins: [i18n] }
  })
}
const row = (w, name) => w.findAll('.cursor-pointer, .cursor-not-allowed')
  .find((e) => e.element.style.paddingLeft && e.text().includes(name))
const lastEmit = (w) => w.emitted('update:modelValue')?.at(-1)[0]

describe('DeptScopeTree', () => {
  it('toggles a department on and off', async () => {
    const w = mountTree(['tokyo'])
    await row(w, 'Osaka').trigger('click')
    expect(lastEmit(w)).toEqual(['tokyo', 'osaka'])
    await row(w, 'Tokyo').trigger('click')
    expect(lastEmit(w)).toEqual([])
  })

  it('shows descendants of a selected department as implied and not selectable', async () => {
    const w = mountTree(['hq'])
    const tokyo = row(w, 'Tokyo')
    expect(tokyo.find('[role=checkbox]').attributes('aria-checked')).toBe('true')
    await tokyo.trigger('click')
    expect(w.emitted('update:modelValue')).toBeUndefined()
  })

  it('lists a selection missing from the tree and lets it be removed', async () => {
    const w = mountTree(['tokyo', 'disabled-dept'])
    expect(w.text()).toContain('disabled-dept')
    await w.find('button[title="role.edit.invalidDepts.remove"]').trigger('click')
    expect(lastEmit(w)).toEqual(['tokyo'])
  })

  it('does not call every selection stale when the tree failed to load', () => {
    expect(mountTree(['tokyo'], { tree: [] }).text()).not.toContain('tokyo')
  })

  it('is inert when disabled', async () => {
    const w = mountTree([], { disabled: true })
    await row(w, 'Tokyo').trigger('click')
    expect(w.emitted('update:modelValue')).toBeUndefined()
  })
})
