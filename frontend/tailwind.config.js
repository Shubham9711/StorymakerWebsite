/** @type {import('tailwindcss').Config} */
module.exports = {
  // Tell Tailwind where to scan for class usage so unused styles are purged in production
  content: [
    "./src/**/*.{html,ts,scss}",
  ],
  theme: {
    extend: {
      colors: {
        // Brand palette — adjust to match your design system
        primary: {
          50:  '#f0f4ff',
          100: '#e0e9ff',
          500: '#4f46e5',   // Indigo — main brand color
          600: '#4338ca',
          700: '#3730a3',
          900: '#1e1b4b',
        },
        accent: {
          400: '#f472b6',   // Pink — highlights, CTAs
          500: '#ec4899',
        },
      },
      fontFamily: {
        sans: ['Inter', 'ui-sans-serif', 'system-ui', 'sans-serif'],
        display: ['Playfair Display', 'Georgia', 'serif'],
      },
    },
  },
  plugins: [
    require('@tailwindcss/forms'),       // Better default form styles
    require('@tailwindcss/typography'),  // Prose styling for generated story text
  ],
};
