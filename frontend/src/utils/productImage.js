export const FALLBACK_APPAREL_IMAGE =
  'https://images.unsplash.com/photo-1523381210434-271e8be1f52b?auto=format&fit=crop&w=800&q=80';

// Replaces known-404 Unsplash photo ID on frontend without altering backend/database
const BROKEN_TRENCH_COAT_ID = 'photo-1539533018447-63fcce667823';
const WORKING_TRENCH_COAT_ID = 'photo-1591047139829-d91aecb6caea';

export function resolveProductImageUrl(url) {
  if (!url) return FALLBACK_APPAREL_IMAGE;
  if (url.includes(BROKEN_TRENCH_COAT_ID)) {
    return url.replace(BROKEN_TRENCH_COAT_ID, WORKING_TRENCH_COAT_ID);
  }
  return url;
}

export function handleImageError(e) {
  e.currentTarget.onerror = null;
  e.currentTarget.src = FALLBACK_APPAREL_IMAGE;
}

export function calculateDiscountPercent(price, originalPrice) {
  const sellingPrice = Number(price) || 0;
  const mrp = Number(originalPrice) || 0;
  if (mrp > sellingPrice && sellingPrice > 0) {
    return Math.round(((mrp - sellingPrice) / mrp) * 100);
  }
  return 0;
}
