import { describe, it, expect } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

/**
 * A stylesheet on an outside host blocks the first paint: where that host is slow or
 * unreachable, the user looks at a blank page. The app and the Keycloak login theme
 * both serve their own fonts.
 */
describe('no page waits for an outside host', () => {
  it.each([
    'index.html',
    'src/styles/main.css',
    'src/styles/fonts.css',
    '../infra/keycloak/themes/access-matrix/login/resources/css/access-matrix.css'
  ])('%s loads nothing from another host', (file) => {
    const source = readFileSync(resolve(process.cwd(), file), 'utf8')
    expect(source.match(/(?:href|src)="(?:https?:)?\/\/[^"]*"/g)).toBeNull()
    expect(source.match(/(?:url\(|@import)\s*['"]?(?:https?:)?\/\/[^'")]*/g)).toBeNull()
  })
})
