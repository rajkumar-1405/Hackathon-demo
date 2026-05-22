import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

// Backend port is :8080 per spec (rule 4.2). Override via VITE_API_PROXY_TARGET if the
// dev machine has another process on :8080 (we ran on :8081 during M1-M3 verification).
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const target = env.VITE_API_PROXY_TARGET || 'http://localhost:8080';
  return {
    plugins: [react()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target,
          changeOrigin: false,
          ws: false,
          configure: (proxy) => {
            proxy.on('proxyReq', (proxyReq, req) => {
              if (req.headers.accept?.includes('text/event-stream')) {
                proxyReq.setHeader('accept', 'text/event-stream');
              }
            });
          },
        },
      },
    },
  };
});
