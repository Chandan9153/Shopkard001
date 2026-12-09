# Urban Threads - Standalone React Frontend

This is the independent React 18 + Vite frontend for the Urban Threads clothing e-commerce platform.

## 🚀 Running the Frontend

### 1. Start Development Server
```bash
cd frontend
npm run dev
```

The frontend will start at **http://localhost:3000**.
It is configured in `vite.config.js` to automatically proxy all API requests (`/api/*` and `/admin/*`) to the Spring Boot backend running on `http://localhost:8080`.

### 2. Build for Production
```bash
npm run build
```
Generates the optimized production bundle in the `dist/` folder.

---

## 📁 Architecture & Components

- **`src/context/`**:
  - `AuthContext.jsx`: Session check (`/api/auth/me`), sign-in, sign-up, sign-out.
  - `CartContext.jsx`: Shopping bag state, quantity manipulation, live count badge.
- **`src/components/`**:
  - `Header.jsx`: Sticky navbar with brand logo, Bag count badge, profile menu.
  - `Footer.jsx`: Brand summary, collections quick-links, customer care links.
  - `ProductCard.jsx`: Clothing card with image, category tag, stock badge, price in ₹, Add to Bag.
  - `Modal.jsx`: Reusable modal dialog for all Admin operations.
  - `RazorpayModal.jsx`: Razorpay test checkout window simulation.
- **`src/pages/`**:
  - `HomePage.jsx`: Category navigation tabs, hero banner, apparel grid.
  - `CartPage.jsx`: Bag items, quantity increment/decrement/delete, Order Summary card.
  - `OrdersPage.jsx`: Order history cards with historical price snapshots and status badges.
  - `LoginPage.jsx` & `RegisterPage.jsx`: Customer authentication.
  - `AdminLoginPage.jsx`: Protected portal for administrators.
  - `AdminDashboard.jsx`: 8 management & sales report cards.
