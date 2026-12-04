import process from 'node:process'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ command, mode }) => {
  const { VITE_COGNITO_USER_POOL_ID, VITE_COGNITO_CLIENT_ID, VITE_API_URL } =
    loadEnv(mode, process.cwd())

  return {
    plugins: [
      react(),
      command === 'build' && publicationPolicy({
        poolId: VITE_COGNITO_USER_POOL_ID,
        clientId: VITE_COGNITO_CLIENT_ID,
        apiUrl: VITE_API_URL,
      }),
    ],
    base: '/CloudOps/',
  }
})

function publicationPolicy({ poolId, clientId, apiUrl }) {
  if (process.env.CLOUDOPS_REQUIRE_PUBLIC_CONFIG && (!poolId || !clientId || !apiUrl)) {
    throw new Error('Set the Cognito pool, app client and API URL before publishing CloudOps.')
  }

  const connections = ["'self'"]
  if (poolId) {
    const region = /^([a-z]+(?:-[a-z]+)+-\d+)_[A-Za-z0-9]+$/.exec(poolId)?.[1]
    if (!region) throw new Error('Invalid CloudOps Cognito user pool ID.')
    const suffix = region.startsWith('cn-') ? 'amazonaws.com.cn' : 'amazonaws.com'
    connections.push('https://cognito-idp.' + region + '.' + suffix)
  }

  if (apiUrl) {
    const api = new URL(apiUrl)
    const loopback = ['localhost', '127.0.0.1', '[::1]'].includes(api.hostname)
    if (api.protocol !== 'https:' && !(api.protocol === 'http:' && loopback)) {
      throw new Error('CloudOps API URL must use HTTPS or local HTTP.')
    }
    if (api.username || api.password || api.search || api.hash) {
      throw new Error('CloudOps API URL cannot contain credentials, a query or a fragment.')
    }
    connections.push(api.origin)
  }

  const policy = [
    "default-src 'none'",
    "script-src 'self'",
    "style-src 'self'",
    "img-src 'self'",
    'connect-src ' + connections.join(' '),
    "base-uri 'none'",
    "form-action 'none'",
  ].join('; ')

  return {
    name: 'cloudops-publication-policy',
    transformIndexHtml() {
      return [{
        tag: 'meta',
        attrs: { 'http-equiv': 'Content-Security-Policy', content: policy },
        injectTo: 'head-prepend',
      }]
    },
  }
}
