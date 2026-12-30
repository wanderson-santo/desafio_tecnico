/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        cream: {
          50: '#FBF7F2',
          100: '#F5EDE3',
          200: '#EADBC8',
        },
        espresso: {
          700: '#4A342A',
          800: '#33231C',
          900: '#211510',
        },
        caramel: {
          400: '#D9A066',
          500: '#C47F3D',
          600: '#A8662B',
        },
        moss: {
          500: '#5F6F52',
          600: '#4B5A40',
        },
      },
      fontFamily: {
        display: ['"Fraunces"', 'Georgia', 'serif'],
        sans: ['"Plus Jakarta Sans"', 'system-ui', 'sans-serif'],
      },
      boxShadow: {
        soft: '0 18px 45px -20px rgba(33, 21, 16, 0.35)',
      },
      keyframes: {
        fadeUp: {
          '0%': { opacity: '0', transform: 'translateY(10px)' },
          '100%': { opacity: '1', transform: 'translateY(0)' },
        },
      },
      animation: {
        'fade-up': 'fadeUp 0.45s ease-out both',
      },
    },
  },
  plugins: [],
}
