package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.ProductSize;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.ProductSizeRepository;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ProductSizeService {

    private final ProductSizeRepository productSizeRepository;
    private final ProductRepository productRepository;

    public ProductSizeService(ProductSizeRepository productSizeRepository,
                              ProductRepository productRepository) {
        this.productSizeRepository = productSizeRepository;
        this.productRepository = productRepository;
    }

    public List<String> sizeKeysForCategory(String categoryName) {
        if ("Kids".equalsIgnoreCase(categoryName)) {
            return List.of("2-3Y", "4-5Y", "6-7Y", "8-9Y", "10-12Y");
        }
        return List.of("XS", "S", "M", "L", "XL", "XXL");
    }

    public Map<String, Integer> buildEvenDistribution(String categoryName, int totalStock) {
        List<String> sizes = sizeKeysForCategory(categoryName);
        int clamped = Math.max(0, totalStock);
        int base = sizes.isEmpty() ? 0 : clamped / sizes.size();
        int rem = sizes.isEmpty() ? 0 : clamped % sizes.size();

        Map<String, Integer> map = new LinkedHashMap<>();
        for (int i = 0; i < sizes.size(); i++) {
            map.put(sizes.get(i), base + (i < rem ? 1 : 0));
        }
        return map;
    }

    public String toJson(Map<String, Integer> map) {
        return new JSONObject(map).toString();
    }

    @Transactional
    public Map<String, Integer> ensureInitialized(Product product) {
        if (product == null || product.getProductId() == null) {
            return Collections.emptyMap();
        }
        List<ProductSize> rows = productSizeRepository.findByProduct_ProductIdOrderByIdAsc(product.getProductId());
        if (!rows.isEmpty()) {
            Map<String, Integer> map = new LinkedHashMap<>();
            for (ProductSize ps : rows) {
                map.put(ps.getSize(), ps.getStock());
            }
            return map;
        }

        Map<String, Integer> initialMap = parseJsonOrDefault(product);
        saveSizeRowsAndSyncProduct(product, initialMap);
        return initialMap;
    }

    @Transactional(readOnly = true)
    public Map<String, Integer> getSizeStockMap(Product product) {
        if (product == null) {
            return Collections.emptyMap();
        }
        if (product.getProductId() != null) {
            List<ProductSize> rows = productSizeRepository.findByProduct_ProductIdOrderByIdAsc(product.getProductId());
            if (!rows.isEmpty()) {
                Map<String, Integer> map = new LinkedHashMap<>();
                for (ProductSize ps : rows) {
                    map.put(ps.getSize(), ps.getStock());
                }
                return map;
            }
        }
        return parseJsonOrDefault(product);
    }

    // Bulk version for product listings: one query for all products instead
    // of one per product (remote database round trips dominate otherwise).
    @Transactional(readOnly = true)
    public Map<Long, Map<String, Integer>> getSizeStockMaps(List<Product> products) {
        Map<Long, Map<String, Integer>> result = new HashMap<>();
        List<Long> ids = products.stream()
                .map(Product::getProductId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        if (!ids.isEmpty()) {
            for (ProductSize ps : productSizeRepository.findByProduct_ProductIdInOrderByIdAsc(ids)) {
                result.computeIfAbsent(ps.getProduct().getProductId(), k -> new LinkedHashMap<>())
                        .put(ps.getSize(), ps.getStock());
            }
        }
        for (Product product : products) {
            if (product.getProductId() != null && !result.containsKey(product.getProductId())) {
                result.put(product.getProductId(), parseJsonOrDefault(product));
            }
        }
        return result;
    }

    @Transactional
    public Map<String, Integer> updateSizeStock(Product product, Integer newTotalStock, Map<String, Integer> requestedMap) {
        Map<String, Integer> target;
        if (requestedMap != null && !requestedMap.isEmpty()) {
            target = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> entry : requestedMap.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank()) continue;
                int qty = entry.getValue() != null ? Math.max(0, entry.getValue()) : 0;
                target.put(entry.getKey().trim(), qty);
            }
        } else {
            if (newTotalStock == null || newTotalStock < 0) {
                throw new IllegalArgumentException("Stock quantity must be 0 or greater");
            }
            String catName = product.getCategory() != null ? product.getCategory().getCategoryName() : "General";
            target = buildEvenDistribution(catName, newTotalStock);
        }
        return saveSizeRowsAndSyncProduct(product, target);
    }

    @Transactional
    public void deductStockForOrder(Product product, String requestedSize, int quantity) {
        if (product == null || product.getProductId() == null) {
            throw new IllegalArgumentException("Product not found");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }

        Product fresh = productRepository.findById(product.getProductId())
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + product.getProductId()));
        int currentTotal = fresh.getStock() != null ? fresh.getStock() : 0;
        if (quantity > currentTotal) {
            throw new IllegalArgumentException("Insufficient stock for " + fresh.getName());
        }

        ensureInitialized(fresh);

        String resolvedSize = resolveSizeLabel(fresh, requestedSize);
        Optional<ProductSize> sizeRowOpt = productSizeRepository.findByProduct_ProductIdAndSizeIgnoreCase(fresh.getProductId(), resolvedSize);
        if (sizeRowOpt.isPresent()) {
            ProductSize sizeRow = sizeRowOpt.get();
            int sizeStock = sizeRow.getStock() != null ? sizeRow.getStock() : 0;
            if (sizeStock < quantity) {
                throw new IllegalArgumentException("Insufficient stock for " + fresh.getName() + " (Size " + sizeRow.getSize() + ")");
            }
            sizeRow.setStock(sizeStock - quantity);
            productSizeRepository.save(sizeRow);
        }

        Map<String, Integer> updatedMap = getSizeStockMap(fresh);
        int sumFromSizes = updatedMap.values().stream().mapToInt(Integer::intValue).sum();
        fresh.setStock(updatedMap.isEmpty() ? Math.max(0, currentTotal - quantity) : sumFromSizes);
        fresh.setSizeStockJson(toJson(updatedMap));
        productRepository.save(fresh);
    }

    @Transactional
    public void restoreStockForCancellation(Product product, String size, int quantity) {
        if (product == null || product.getProductId() == null || quantity <= 0) {
            return;
        }
        Product fresh = productRepository.findById(product.getProductId()).orElse(product);
        ensureInitialized(fresh);

        String resolvedSize = resolveSizeLabel(fresh, size);
        ProductSize sizeRow = productSizeRepository.findByProduct_ProductIdAndSizeIgnoreCase(fresh.getProductId(), resolvedSize)
                .orElseGet(() -> new ProductSize(fresh, resolvedSize, 0));
        sizeRow.setStock((sizeRow.getStock() != null ? sizeRow.getStock() : 0) + quantity);
        productSizeRepository.save(sizeRow);

        Map<String, Integer> updatedMap = getSizeStockMap(fresh);
        int total = updatedMap.values().stream().mapToInt(Integer::intValue).sum();
        fresh.setStock(total);
        fresh.setSizeStockJson(toJson(updatedMap));
        productRepository.save(fresh);
    }

    @Transactional(readOnly = true)
    public int getAvailableStockForSize(Product product, String requestedSize) {
        if (product == null) return 0;
        Map<String, Integer> map = getSizeStockMap(product);
        if (map.isEmpty()) {
            return product.getStock() != null ? product.getStock() : 0;
        }
        String resolved = resolveSizeLabel(product, requestedSize);
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (e.getKey().equalsIgnoreCase(resolved)) {
                return e.getValue() != null ? e.getValue() : 0;
            }
        }
        return product.getStock() != null ? product.getStock() : 0;
    }

    private Map<String, Integer> saveSizeRowsAndSyncProduct(Product product, Map<String, Integer> target) {
        List<ProductSize> existingRows = productSizeRepository.findByProduct_ProductIdOrderByIdAsc(product.getProductId());
        Map<String, ProductSize> bySizeLower = new LinkedHashMap<>();
        for (ProductSize row : existingRows) {
            bySizeLower.put(row.getSize().toLowerCase(Locale.ROOT), row);
        }

        // Remove sizes not in target when replacing explicitly
        for (ProductSize old : existingRows) {
            boolean stillPresent = target.keySet().stream().anyMatch(k -> k.equalsIgnoreCase(old.getSize()));
            if (!stillPresent) {
                productSizeRepository.delete(old);
            }
        }

        int total = 0;
        Map<String, Integer> clean = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> entry : target.entrySet()) {
            String key = entry.getKey().trim();
            int qty = Math.max(0, entry.getValue() != null ? entry.getValue() : 0);
            ProductSize row = bySizeLower.get(key.toLowerCase(Locale.ROOT));
            if (row == null) {
                row = new ProductSize(product, key, qty);
            } else {
                row.setSize(key);
                row.setStock(qty);
            }
            productSizeRepository.save(row);
            clean.put(key, qty);
            total += qty;
        }

        product.setStock(total);
        product.setSizeStockJson(toJson(clean));
        productRepository.save(product);
        return clean;
    }

    private Map<String, Integer> parseJsonOrDefault(Product product) {
        String raw = product.getSizeStockJson();
        if (raw != null && !raw.isBlank()) {
            try {
                JSONObject json = new JSONObject(raw);
                Map<String, Integer> map = new LinkedHashMap<>();
                for (String key : json.keySet()) {
                    map.put(key, Math.max(0, json.optInt(key, 0)));
                }
                if (!map.isEmpty()) {
                    return map;
                }
            } catch (Exception ignored) {
            }
        }
        String catName = product.getCategory() != null ? product.getCategory().getCategoryName() : "General";
        int total = product.getStock() != null ? product.getStock() : 0;
        return buildEvenDistribution(catName, total);
    }

    private String resolveSizeLabel(Product product, String requestedSize) {
        if (requestedSize != null && !requestedSize.isBlank()) {
            return requestedSize.trim();
        }
        String catName = product.getCategory() != null ? product.getCategory().getCategoryName() : "General";
        return "Kids".equalsIgnoreCase(catName) ? "6-7Y" : "M";
    }
}
