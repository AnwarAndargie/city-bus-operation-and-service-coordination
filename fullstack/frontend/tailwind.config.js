/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ['./src/**/*.{html,ts}'],
  theme: {
    extend: {
      colors: {
        bus: {
          primary: '#1E40AF',
          teal: '#0F766E',
          accent: '#F97316',
          amber: '#F59E0B'
        }
      }
    }
  },
  plugins: []
}
