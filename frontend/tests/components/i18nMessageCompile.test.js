import { describe, it, expect } from 'vitest'
import { baseCompile } from '@intlify/message-compiler'

import en from '@/lang/en.js'
import jaJP from '@/lang/ja_JP.js'
import zhCN from '@/lang/zh_CN.js'
import zhTW from '@/lang/zh_TW.js'
import koKR from '@/lang/ko_KR.js'

/**
 * vue-i18n compiles a message the first time t() renders it. A syntax error — a bare `@`,
 * an unbalanced `{` — is only logged in dev, but THROWS in a production build and takes the
 * whole component down with it. So every message has to go through the same compiler here.
 */
const LOCALES = { en, ja_JP: jaJP, zh_CN: zhCN, zh_TW: zhTW, ko_KR: koKR }

function messages(node, path = '', out = []) {
  if (typeof node === 'string') out.push([path, node])
  else for (const [k, v] of Object.entries(node)) messages(v, path ? `${path}.${k}` : k, out)
  return out
}

/** The compiler reports errors only to `onError`; without one it stays silent. */
function compileErrors(message) {
  const errors = []
  baseCompile(message, { onError: (e) => errors.push(e.message) })
  return errors
}

describe.each(Object.entries(LOCALES))('messages of %s', (_, tree) => {
  const all = messages(tree)

  it('all compile', () => {
    expect(compileErrors('a@example.com'), 'the check itself must notice a bare @').not.toEqual([])
    // The labels from lang/generated/*.json are part of the tree.
    expect(all.some(([path]) => path === 'permission.user:read')).toBe(true)
    expect(all.length).toBeGreaterThan(500)

    const broken = all
      .map(([path, message]) => [path, message, ...compileErrors(message)])
      .filter((entry) => entry.length > 2)
    expect(broken).toEqual([])
  })
})
