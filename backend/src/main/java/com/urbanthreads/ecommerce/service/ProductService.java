package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.ProductResponse;
import com.urbanthreads.ecommerce.entity.Category;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.ProductImage;
import com.urbanthreads.ecommerce.entity.ProductReview;
import com.urbanthreads.ecommerce.repository.CategoryRepository;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.ProductReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ProductReviewRepository productReviewRepository;
    private final ProductSizeService productSizeService;

    public ProductService(ProductRepository productRepository,
                          CategoryRepository categoryRepository,
                          ProductReviewRepository productReviewRepository,
                          ProductSizeService productSizeService) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.productReviewRepository = productReviewRepository;
        this.productSizeService = productSizeService;
    }

    @Transactional(readOnly = true)
    public List<Category> getAllCategories() {
        return categoryRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getProducts(String categoryName) {
        List<Product> products;
        if (categoryName != null && !categoryName.trim().isEmpty() && !categoryName.equalsIgnoreCase("all")) {
            products = productRepository.findByCategory_CategoryNameIgnoreCase(categoryName.trim());
        } else {
            products = productRepository.findAll();
        }

        return mapToProductResponses(products);
    }

    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));
        return mapToProductResponse(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getSimilarProducts(Long productId) {
        Product current = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        String catName = current.getCategory() != null ? current.getCategory().getCategoryName() : null;
        List<Product> allProducts = productRepository.findAll();

        List<Product> sameCategory = allProducts.stream()
                .filter(p -> !Objects.equals(p.getProductId(), productId))
                .filter(p -> catName != null && p.getCategory() != null && catName.equalsIgnoreCase(p.getCategory().getCategoryName()))
                .collect(Collectors.toList());

        List<Product> others = allProducts.stream()
                .filter(p -> !Objects.equals(p.getProductId(), productId))
                .filter(p -> sameCategory.stream().noneMatch(s -> Objects.equals(s.getProductId(), p.getProductId())))
                .collect(Collectors.toList());

        List<Product> combined = new ArrayList<>(sameCategory);
        for (Product p : others) {
            if (combined.size() >= 6) break;
            combined.add(p);
        }

        return mapToProductResponses(combined.stream().limit(6).collect(Collectors.toList()));
    }

    // Bulk mapping for listings: reviews and size-stock for every product are
    // loaded with one query each. Mapping product-by-product issued ~3 extra
    // queries per product, which took ~90s for 120 products against the
    // remote Aiven database.
    public List<ProductResponse> mapToProductResponses(List<Product> products) {
        List<Long> ids = products.stream()
                .map(Product::getProductId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<Long, List<ProductReview>> reviewsByProduct = new HashMap<>();
        if (!ids.isEmpty()) {
            for (ProductReview review : productReviewRepository.findByProduct_ProductIdInOrderByCreatedAtDesc(ids)) {
                if (!review.isHiddenByAdmin()) {
                    reviewsByProduct.computeIfAbsent(review.getProduct().getProductId(), k -> new ArrayList<>())
                            .add(review);
                }
            }
        }

        Map<Long, Map<String, Integer>> sizeStockByProduct = productSizeService.getSizeStockMaps(products);

        return products.stream()
                .map(product -> mapToProductResponse(
                        product,
                        reviewsByProduct.getOrDefault(product.getProductId(), Collections.emptyList()),
                        sizeStockByProduct.getOrDefault(product.getProductId(), Collections.emptyMap())))
                .collect(Collectors.toList());
    }

    public ProductResponse mapToProductResponse(Product product) {
        List<ProductReview> reviews = product.getProductId() != null
                ? productReviewRepository.findByProduct_ProductIdOrderByCreatedAtDesc(product.getProductId())
                        .stream().filter(r -> !r.isHiddenByAdmin()).collect(Collectors.toList())
                : Collections.emptyList();
        return mapToProductResponse(product, reviews, productSizeService.getSizeStockMap(product));
    }

    private ProductResponse mapToProductResponse(Product product, List<ProductReview> reviews,
                                                 Map<String, Integer> sizeStock) {
        List<String> imageUrls = product.getImages() != null
                ? product.getImages().stream().map(ProductImage::getImageUrl).collect(Collectors.toList())
                : Collections.emptyList();

        // Calculate Amazon / Flipkart style MRP (Original Price for discount badge)
        BigDecimal originalPrice = product.getPrice().multiply(new BigDecimal("1.70")).setScale(0, RoundingMode.CEILING);

        // Visible database reviews are passed in by the caller (bulk-loaded
        // for listings, single query for one product).
        double rating;
        int reviewCount = reviews.size();
        if (reviewCount > 0) {
            double avg = reviews.stream().mapToInt(ProductReview::getRating).average().orElse(4.5);
            rating = Math.round(avg * 10.0) / 10.0;
        } else {
            rating = 0.0;
        }

        String catName = product.getCategory() != null ? product.getCategory().getCategoryName() : "General";
        List<String> sizes = "Kids".equalsIgnoreCase(catName)
                ? Arrays.asList("2-3Y", "4-5Y", "6-7Y", "8-9Y", "10-12Y")
                : Arrays.asList("XS", "S", "M", "L", "XL", "XXL");

        List<String> highlights = Arrays.asList(
                "100% Breathable & Pre-shrunk Premium Fabric",
                "Fade-resistant & Durable Everyday Styling",
                "Tailored Comfort Fit for All Day Ease",
                "7-Day Hassle-Free Returns & Exchange"
        );

        Map<String, String> specifications = new LinkedHashMap<>();
        specifications.put("Material Composition", "100% Combed Cotton / Viscose Blend");
        specifications.put("Fit Type", "Contemporary Regular Fit");
        specifications.put("Care Instructions", "Machine wash cold with like colors, tumble dry low");
        specifications.put("Pattern", "Textured Solid & Contemporary Tailoring");
        specifications.put("Country of Origin", "India");
        specifications.put("Warranty", "6 Months Quality Guarantee on Fabric & Stitching");

        ProductResponse resp = new ProductResponse(
                product.getProductId(),
                product.getName(),
                product.getDescription(),
                product.getPrice(),
                originalPrice,
                product.getStock(),
                product.getCategory() != null ? product.getCategory().getCategoryName() : "General",
                imageUrls,
                rating,
                reviewCount,
                sizes,
                highlights,
                specifications
        );
        resp.setSizeStock(sizeStock);
        return resp;
    }
}
