import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';
// Backend port is :8080 per spec (rule 4.2). Override via VITE_API_PROXY_TARGET if the
// dev machine has another process on :8080 (we ran on :8081 during M1-M3 verification).
export default defineConfig(function (_a) {
    var mode = _a.mode;
    var env = loadEnv(mode, process.cwd(), '');
    var target = env.VITE_API_PROXY_TARGET || 'http://localhost:8080';
    return {
        plugins: [react()],
        server: {
            port: 5173,
            strictPort: true,
            proxy: {
                '/api': {
                    target: target,
                    changeOrigin: false,
                    ws: false,
                    configure: function (proxy) {
                        proxy.on('proxyReq', function (proxyReq, req) {
                            var _a;
                            if ((_a = req.headers.accept) === null || _a === void 0 ? void 0 : _a.includes('text/event-stream')) {
                                proxyReq.setHeader('accept', 'text/event-stream');
                            }
                        });
                    },
                },
            },
        },
    };
});
