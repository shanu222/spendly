/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,jsx}"],
  theme: {
    extend: {
      fontFamily: {
        sans: ["Inter", "system-ui", "sans-serif"],
        display: ["'Plus Jakarta Sans'", "Inter", "sans-serif"],
      },
      colors: {
        ink: { DEFAULT: "#0F1E2E", 2: "#33475B", 3: "#6B7C8F" },
        paper: "#F6F7F3",
        line: "#E4E7E1",
        brand: { 50: "#ECFDF6", 100: "#D1FAE9", 200: "#A6F2D3", 400: "#34C796", 500: "#12A67A", 600: "#0B8A66", 700: "#0A6E53", 800: "#0B5844", 900: "#0A4838" },
        sun: { 100: "#FEF3C7", 500: "#F5A524", 700: "#B4730C" },
        rose: { 50: "#FFF1F3", 500: "#E5484D", 700: "#B4232A" },
      },
      boxShadow: {
        card: "0 1px 2px rgba(15,30,46,.04), 0 4px 16px -6px rgba(15,30,46,.08)",
        lift: "0 10px 30px -12px rgba(15,30,46,.25)",
      },
      borderRadius: { xl2: "1.25rem" },
    },
  },
  plugins: [],
};
