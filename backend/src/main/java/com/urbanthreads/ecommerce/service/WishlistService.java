package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.ProductResponse;
import com.urbanthreads.ecommerce.entity.Product;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.entity.WishlistItem;
import com.urbanthreads.ecommerce.repository.ProductRepository;
import com.urbanthreads.ecommerce.repository.WishlistItemRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class WishlistService {

    private final WishlistItemRepository wishlistRepository;
    private final ProductRepository productRepository;
    private final AuthService authService;
    private final ProductService productService;

    public WishlistService(WishlistItemRepository wishlistRepository,
                           ProductRepository productRepository,
                           AuthService authService,
                           ProductService productService) {
        this.wishlistRepository = wishlistRepository;
        this.productRepository = productRepository;
        this.authService = authService;
        this.productService = productService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getWishlist(String username) {
        User user = authService.getUserByUsername(username);
        return wishlistRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId()).stream()
                .map(item -> productService.mapToProductResponse(item.getProduct()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Long> getWishlistProductIds(String username) {
        User user = authService.getUserByUsername(username);
        return wishlistRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId()).stream()
                .map(item -> item.getProduct().getProductId())
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> toggleWishlist(String username, Long productId) {
        User user = authService.getUserByUsername(username);
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + productId));

        Optional<WishlistItem> existing = wishlistRepository
                .findByUser_UserIdAndProduct_ProductId(user.getUserId(), productId);

        boolean wishlisted;
        if (existing.isPresent()) {
            wishlistRepository.delete(existing.get());
            wishlisted = false;
        } else {
            wishlistRepository.save(new WishlistItem(user, product));
            wishlisted = true;
        }

        List<Long> ids = wishlistRepository.findByUser_UserIdOrderByCreatedAtDesc(user.getUserId()).stream()
                .map(item -> item.getProduct().getProductId())
                .collect(Collectors.toList());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("wishlisted", wishlisted);
        res.put("productIds", ids);
        res.put("count", ids.size());
        res.put("message", wishlisted ? "Added to Wishlist" : "Removed from Wishlist");
        return res;
    }

    @Transactional
    public void removeFromWishlist(String username, Long productId) {
        User user = authService.getUserByUsername(username);
        wishlistRepository.deleteByUser_UserIdAndProduct_ProductId(user.getUserId(), productId);
    }
}
