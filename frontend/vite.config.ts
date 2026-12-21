import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Keyclaok premis-web 클라이언트에 등록한 주소가 http://localhost:5173 이라 포트를 고정함
export default defineConfig({
    plugins: [react()],
    server: {
        port: 5173,
        strictPort: true,
    },
})