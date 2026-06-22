/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        background:  '#0f1117',
        surface:     '#1a1d2e',
        surfaceHigh: '#242740',
        border:      '#2e3148',
        accent:      '#7c3aed',
        accentBlue:  '#3b82f6',
        textPrimary: '#f1f5f9',
        textMuted:   '#94a3b8',
        textDim:     '#64748b',
        success:     '#10b981',
        warning:     '#f59e0b',
        danger:      '#ef4444',
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', 'sans-serif'],
        mono: ['JetBrains Mono', 'Menlo', 'monospace'],
      },
      boxShadow: {
        glow:    '0 0 20px rgba(124, 58, 237, 0.3)',
        glowBlue:'0 0 20px rgba(59, 130, 246, 0.3)',
        card:    '0 4px 24px rgba(0,0,0,0.4)',
        deep:    '0 8px 40px rgba(0,0,0,0.6)',
      },
      backgroundImage: {
        'gradient-brand': 'linear-gradient(135deg, #7c3aed 0%, #3b82f6 100%)',
        'gradient-surface': 'linear-gradient(180deg, #1a1d2e 0%, #151724 100%)',
      },
      animation: {
        'slide-down': 'slideDown 0.2s ease-out',
        'fade-in':    'fadeIn 0.15s ease-out',
        'pulse-soft': 'pulseSoft 2s ease-in-out infinite',
      },
      keyframes: {
        slideDown: {
          '0%':   { opacity: '0', transform: 'translateY(-8px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
        fadeIn: {
          '0%':   { opacity: '0' },
          '100%': { opacity: '1' },
        },
        pulseSoft: {
          '0%, 100%': { opacity: '1' },
          '50%':      { opacity: '0.6' },
        },
      },
    },
  },
  plugins: [],
}
