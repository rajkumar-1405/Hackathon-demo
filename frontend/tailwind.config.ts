import type { Config } from 'tailwindcss';

// Warm-teal palette per .claude/ui.md. Token names mirror src/theme/palette.ts.
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        cream: {
          50: '#FBF7EE',
          100: '#F4ECDB',
          200: '#E9DEC4',
        },
        teal: {
          50: '#E6F4F1',
          300: '#7FBFB0',
          500: '#2E8B7A',
          700: '#1F5F54',
          900: '#0E332D',
        },
        coral: {
          400: '#E8826F',
          600: '#B85844',
        },
        mint: {
          300: '#A8D8C4',
          700: '#2F7558',
        },
        amber: {
          300: '#F1C97B',
          500: '#D89A3F',
          700: '#9A6B22',
        },
        slate: {
          500: '#7A7268',
          700: '#4A453E',
        },
      },
      fontFamily: {
        body: ['Inter', 'system-ui', 'sans-serif'],
        display: ['"Plus Jakarta Sans"', 'system-ui', 'sans-serif'],
      },
      borderRadius: {
        bubble: '0.75rem',
        card: '1rem',
      },
      boxShadow: {
        card: '0 1px 2px rgba(31,95,84,0.08), 0 4px 12px rgba(31,95,84,0.06)',
      },
      keyframes: {
        dot: {
          '0%, 80%, 100%': { opacity: '0.3', transform: 'translateY(0)' },
          '40%': { opacity: '1', transform: 'translateY(-2px)' },
        },
        cardIn: {
          '0%': { opacity: '0', transform: 'translateY(8px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
      },
      animation: {
        dot: 'dot 1.4s infinite ease-in-out',
        cardIn: 'cardIn 200ms ease-out',
      },
    },
  },
  plugins: [],
} satisfies Config;
