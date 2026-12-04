import assert from 'node:assert/strict'
import { createHash } from 'node:crypto'
import { readFile, readdir, writeFile } from 'node:fs/promises'
import { join } from 'node:path'

const directory = new URL('../dist/', import.meta.url)
const index = new URL('index.html', directory)
const entries = await readdir(directory, { recursive: true, withFileTypes: true })
const files = entries.map((entry) => {
  assert(!entry.isSymbolicLink(), 'Publication contains a symlink')
  return join(entry.parentPath, entry.name)
})
const allowed = /[/\\]dist[/\\](?:index\.html|favicon\.svg|icons\.svg|assets(?:[/\\][\w.-]+\.(?:js|css))?)$/
assert(files.every((file) => allowed.test(file)), 'Publication contains unexpected files')

let html = await readFile(index, 'utf8')
const policy = html.match(/<meta http-equiv="Content-Security-Policy" content="([^"]+)">/)
assert(policy, 'Publication is missing its Content Security Policy')
const directives = policy[1].replaceAll('&#39;', "'").split('; ')
assert(directives.includes("default-src 'none'") && directives.includes("script-src 'self'"),
  'Publication must restrict scripts and other resources by default')
assert(!/unsafe-inline|unsafe-eval/.test(policy[1]), 'Publication allows unsafe browser execution')
assert(policy.index < html.search(/<script\b/), 'Browser policy must precede scripts')

const entryAssets = [
  ...html.matchAll(/<script\b[^>]*>[\s\S]*?<\/script>/g),
  ...html.matchAll(/<link\b(?=[^>]*\brel="stylesheet")[^>]*>/g),
]
assert(entryAssets.some(([tag]) => tag.startsWith('<script')), 'Publication is missing its entry script')
assert(entryAssets.some(([tag]) => tag.startsWith('<link')), 'Publication is missing its entry stylesheet')

const seal = process.argv.includes('--seal')
for (const [tag] of entryAssets) {
  const asset = tag.match(/\b(?:src|href)="\/CloudOps\/(assets\/[\w.-]+\.(?:js|css))"/)
  assert(asset, 'Entry assets must be external files from the CloudOps build')
  assert(!tag.startsWith('<script') || /><\/script>$/.test(tag), 'Inline script contents are forbidden')
  const contents = await readFile(new URL(asset[1], directory))
  const integrity = 'integrity="sha384-' + createHash('sha384').update(contents).digest('base64') + '"'
  if (seal) {
    html = html.replace(tag, tag.replace('>', ' ' + integrity + '>'))
  } else {
    assert(tag.includes(integrity), 'Entry asset integrity mismatch: ' + asset[1])
  }
}

if (seal) await writeFile(index, html)
console.log('CloudOps publication policy, asset allowlist and entry integrity checked.')
