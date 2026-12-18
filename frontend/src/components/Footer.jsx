import React from 'react';

export default function Footer({ onCategoryClick, navigateTo }) {
  return (
    <footer className="site-footer">
      <div className="container footer-content">
        <div className="footer-col">
          <div className="brand-logo footer-logo">
            <span className="brand-symbol">🛒</span>
            <span className="brand-name">SHOPKART</span>
          </div>
          <p className="tagline">
            Thoughtfully crafted contemporary apparel designed for comfort, confidence, and enduring everyday style.
          </p>
        </div>

        <div className="footer-col">
          <h4>Collections</h4>
          <ul>
            <li><a href="#men" onClick={(e) => { e.preventDefault(); onCategoryClick("Men"); }}>Men</a></li>
            <li><a href="#women" onClick={(e) => { e.preventDefault(); onCategoryClick("Women"); }}>Women</a></li>
            <li><a href="#kids" onClick={(e) => { e.preventDefault(); onCategoryClick("Kids"); }}>Kids</a></li>
            <li><a href="#ethnic" onClick={(e) => { e.preventDefault(); onCategoryClick("Ethnic Wear"); }}>Ethnic Wear</a></li>
            <li><a href="#hoodies" onClick={(e) => { e.preventDefault(); onCategoryClick("Hoodies & Tees"); }}>Hoodies & Tees</a></li>
            <li><a href="#winter" onClick={(e) => { e.preventDefault(); onCategoryClick("Winter Wear"); }}>Winter Wear</a></li>
          </ul>
        </div>

        <div className="footer-col">
          <h4>Customer Care</h4>
          <ul>
            <li><a href="#orders" onClick={(e) => { e.preventDefault(); navigateTo('orders'); }}>Track Orders</a></li>
            <li><a href="#shipping" onClick={(e) => { e.preventDefault(); alert('Free standard shipping on all orders above ₹1,999!'); }}>Shipping & Delivery</a></li>
            <li><a href="#security" onClick={(e) => { e.preventDefault(); navigateTo('security'); }}>Account Security</a></li>
            <li><a href="#support-queries" onClick={(e) => { e.preventDefault(); navigateTo('support-queries'); }}>Support &amp; Queries</a></li>
          </ul>
        </div>
      </div>

      <div className="footer-bottom">
        <div className="container bottom-inner">
          <p>&copy; 2026 Shopkart Apparel Co. All rights reserved. | Built according to Course PRD Specification.</p>
          <div className="footer-legal">
            <a href="#privacy" onClick={(e) => e.preventDefault()}>Privacy Policy</a>
            <a href="#terms" onClick={(e) => e.preventDefault()}>Terms of Service</a>
            <a href="#settings" onClick={(e) => { e.preventDefault(); navigateTo('admin-login'); }}>Settings</a>
          </div>
        </div>
      </div>
    </footer>
  );
}
