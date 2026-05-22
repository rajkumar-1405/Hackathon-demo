// Mirrors tailwind.config.ts and .claude/ui.md.
// Import as `palette.teal[500]` etc. when raw hex values are needed (e.g. SVGs, inline styles).

export const palette = {
  cream: { 50: '#FBF7EE', 100: '#F4ECDB', 200: '#E9DEC4' },
  teal: { 50: '#E6F4F1', 300: '#7FBFB0', 500: '#2E8B7A', 700: '#1F5F54', 900: '#0E332D' },
  coral: { 400: '#E8826F', 600: '#B85844' },
  mint: { 300: '#A8D8C4', 700: '#2F7558' },
  amber: { 300: '#F1C97B', 500: '#D89A3F', 700: '#9A6B22' },
  slate: { 500: '#7A7268', 700: '#4A453E' },
} as const;
