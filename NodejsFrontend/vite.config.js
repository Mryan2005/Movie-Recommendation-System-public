import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  server: {
    proxy: {
      '/api/recommendations': 'http://localhost:8082',
      '/api/health': 'http://localhost:8082',
    },
  },
  plugins: [vue(), {
    name: 'image-proxy',
    configureServer(server) {
      server.middlewares.use('/image-proxy', async (req, res) => {
        const targetUrl = new URL(req.url, 'http://localhost').searchParams.get('url')
        if (!targetUrl) {
          res.statusCode = 400
          res.end('Missing url param')
          return
        }
        try {
          const response = await fetch(targetUrl, {
            headers: { Referer: 'https://movie.douban.com/' }
          })
          const contentType = response.headers.get('content-type')
          if (contentType) res.setHeader('Content-Type', contentType)
          res.setHeader('Cache-Control', 'public, max-age=86400')
          const buffer = await response.arrayBuffer()
          res.end(Buffer.from(buffer))
        } catch {
          res.statusCode = 502
          res.end('Image fetch failed')
        }
      })
    }
  }],
})
