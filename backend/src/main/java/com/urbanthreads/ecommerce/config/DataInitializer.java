package com.urbanthreads.ecommerce.config;

import com.urbanthreads.ecommerce.entity.*;
import com.urbanthreads.ecommerce.repository.*;
import com.urbanthreads.ecommerce.service.ProductSizeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductImageRepository productImageRepository;
    private final ProductSizeRepository productSizeRepository;
    private final ProductSizeService productSizeService;
    private final ProductReviewRepository productReviewRepository;
    private final CouponRepository couponRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final String demoCustomerEmail;
    private final String demoCustomerPassword;

    public DataInitializer(UserRepository userRepository,
                           CategoryRepository categoryRepository,
                           ProductRepository productRepository,
                           ProductImageRepository productImageRepository,
                           ProductSizeRepository productSizeRepository,
                           ProductSizeService productSizeService,
                           ProductReviewRepository productReviewRepository,
                           CouponRepository couponRepository,
                           PasswordEncoder passwordEncoder,
                           @Value("${app.seed.admin.email:admin@urbanthreads.com}") String adminEmail,
                           @Value("${app.seed.admin.password:}") String adminPassword,
                           @Value("${app.seed.demo-customer.email:customer@urbanthreads.com}") String demoCustomerEmail,
                           @Value("${app.seed.demo-customer.password:}") String demoCustomerPassword) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productImageRepository = productImageRepository;
        this.productSizeRepository = productSizeRepository;
        this.productSizeService = productSizeService;
        this.productReviewRepository = productReviewRepository;
        this.couponRepository = couponRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = (adminEmail == null || adminEmail.isBlank()) ? "admin@urbanthreads.com" : adminEmail.trim();
        this.adminPassword = adminPassword;
        this.demoCustomerEmail = (demoCustomerEmail == null || demoCustomerEmail.isBlank()) ? "customer@urbanthreads.com" : demoCustomerEmail.trim();
        this.demoCustomerPassword = demoCustomerPassword;
    }

    private record SeedProduct(String name, String description, String price, int stock, String photoId) {}

    // Deliberately NOT one big @Transactional: on a remote free-tier database
    // (Render -> Aiven) seeding is thousands of round trips. Committing each
    // save as it goes makes progress visible, keeps one slow step from
    // rolling back everything, and lets a restart resume instead of redoing
    // the whole seed inside a single long transaction.
    @Override
    public void run(String... args) {
        log.info("DataInitializer starting: categories={}, products={}",
                categoryRepository.count(), productRepository.count());
        // 1. Seed Admin & demo Customer accounts only if absent, and only when their
        //    password is provided via environment (ADMIN_PASSWORD / DEMO_CUSTOMER_PASSWORD).
        //    No default passwords: this is a public repo, so a hardcoded fallback would
        //    be a known credential on every deployment.
        seedUserIfAbsent("admin", adminEmail, adminPassword, Role.ADMIN, "ADMIN_PASSWORD");
        seedUserIfAbsent("customer", demoCustomerEmail, demoCustomerPassword, Role.CUSTOMER, "DEMO_CUSTOMER_PASSWORD");

        // 2. Seed categories and sample products when no products exist yet
        //    (never delete/overwrite existing data; category/product creation
        //    is guarded by name, so a restart after a partial seed resumes)
        if (productRepository.count() == 0) {
            Category mens = ensureCategory("Men");
            Category womens = ensureCategory("Women");
            Category kids = ensureCategory("Kids");
            Category ethnic = ensureCategory("Ethnic Wear");
            Category streetwear = ensureCategory("Hoodies & Tees");
            Category winter = ensureCategory("Winter Wear");

            seedCategoryProducts(mens, mensProducts());
            seedCategoryProducts(womens, womensProducts());
            seedCategoryProducts(kids, kidsProducts());
            seedCategoryProducts(ethnic, ethnicProducts());
            seedCategoryProducts(streetwear, hoodiesAndTeesProducts());
            seedCategoryProducts(winter, winterProducts());
            log.info("Seeded sample catalog: categories={}, products={}",
                    categoryRepository.count(), productRepository.count());
        } else if (productSizeRepository.count() == 0 && productRepository.count() > 0) {
            // Non-destructive backfill of product_sizes for upgraded databases
            for (Product p : productRepository.findAll()) {
                productSizeService.ensureInitialized(p);
            }
        }

        // 3. Seed initial realistic reviews only if reviews table is empty
        if (productReviewRepository.count() == 0) {
            for (Product p : productRepository.findAll()) {
                seedReviewsForProduct(p);
            }
        }

        // 4. Seed active promotional coupon codes only if coupons table is empty
        if (couponRepository.count() == 0) {
            log.info("Seeding promotional coupons");
            couponRepository.save(new Coupon("SHOP10", "PERCENT", new BigDecimal("10"), new BigDecimal("999"), new BigDecimal("500"), true, "10% OFF (up to ₹500) on orders ₹999+"));
            couponRepository.save(new Coupon("SAVE200", "FLAT", new BigDecimal("200"), new BigDecimal("1499"), null, true, "Flat ₹200 OFF on orders ₹1,499+"));
            couponRepository.save(new Coupon("WELCOME15", "PERCENT", new BigDecimal("15"), new BigDecimal("1999"), new BigDecimal("750"), true, "15% OFF (up to ₹750) on orders ₹1,999+"));
            Coupon first10 = new Coupon("FIRST10", "PERCENT", new BigDecimal("10"), new BigDecimal("499"), new BigDecimal("500"), true, "10% OFF (up to ₹500) for your 1st ShopKart order ₹499+");
            first10.setFirstOrderOnly(true);
            couponRepository.save(first10);
            couponRepository.save(new Coupon("ORDER10", "PERCENT", new BigDecimal("10"), new BigDecimal("500"), null, true, "10% OFF on orders ₹500+"));
            couponRepository.save(new Coupon("ORDER15", "PERCENT", new BigDecimal("15"), new BigDecimal("1000"), null, true, "15% OFF on orders ₹1,000+"));
            couponRepository.save(new Coupon("ORDER20", "PERCENT", new BigDecimal("20"), new BigDecimal("2000"), null, true, "20% OFF on orders ₹2,000+"));
        }

        log.info("DataInitializer finished: categories={}, products={}, coupons={}",
                categoryRepository.count(), productRepository.count(), couponRepository.count());
    }

    private void seedUserIfAbsent(String username, String email, String password, Role role, String passwordEnvVar) {
        if (userRepository.existsByEmailIgnoreCase(email) || userRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        if (password == null || password.isBlank()) {
            log.warn("{} is not set; skipping seeding of {} user '{}'. Set {} in the environment to create this account.",
                    passwordEnvVar, role, username, passwordEnvVar);
            return;
        }
        userRepository.save(new User(username, email, passwordEncoder.encode(password), role));
        log.info("Seeded {} user '{}'.", role, username);
    }

    private Category ensureCategory(String name) {
        return categoryRepository.findByCategoryName(name)
                .orElseGet(() -> categoryRepository.save(new Category(name)));
    }

    private void seedCategoryProducts(Category category, List<SeedProduct> items) {
        log.info("Seeding {} products for category '{}'", items.size(), category.getCategoryName());
        for (SeedProduct item : items) {
            if (!productRepository.existsByNameIgnoreCase(item.name())) {
                createProduct(
                        item.name(),
                        item.description(),
                        new BigDecimal(item.price()),
                        item.stock(),
                        category,
                        generateProductAngles("https://images.unsplash.com/" + item.photoId())
                );
            }
        }
    }

    private List<SeedProduct> mensProducts() {
        return List.of(
                new SeedProduct("Classic Oxford Cotton Shirt", "Premium 100% breathable cotton slim-fit button-down shirt in crisp light blue.", "1499.00", 45, "photo-1596755094514-f87e34085b2c"),
                new SeedProduct("Tailored Chino Trousers", "Stretch cotton chinos designed for effortless smart casual style in sand beige.", "1899.00", 60, "photo-1473966968600-fa801b869a1a"),
                new SeedProduct("Vintage Rugged Denim Jacket", "Classic mid-wash rugged denim jacket with antiqued brass hardware and flap pockets.", "2999.00", 30, "photo-1551028719-00167b16eac5"),
                new SeedProduct("Men Linen Mandarin Collar Shirt", "Lightweight breathable pure linen casual shirt with rolled cuff tabs for warm days.", "1699.00", 42, "photo-1602810318383-e386cc2a3ccf"),
                new SeedProduct("Men Slim Fit Formal Dress Shirt", "Crisp combed cotton formal shirt with structured spread collar and wrinkle-resistant finish.", "1599.00", 50, "photo-1598033129183-c4f50c736f10"),
                new SeedProduct("Men Casual Checked Flannel Shirt", "Soft brushed cotton tartan flannel shirt built for effortless weekend layering.", "1399.00", 38, "photo-1516826957135-700dedea698c"),
                new SeedProduct("Men Indigo Tapered Selvedge Jeans", "Stretchable mid-rise denim jeans in deep indigo wash with reinforced stitching.", "2299.00", 55, "photo-1542272604-787c3835535d"),
                new SeedProduct("Men Tailored Urban Blazer", "Structured two-button smart casual blazer with notch lapels and breathable lining.", "4499.00", 20, "photo-1617137968427-85924c800a22"),
                new SeedProduct("Men Pique Cotton Polo T-Shirt", "Classic 220 GSM honeycomb knit polo shirt with ribbed collar and twin-button placket.", "999.00", 80, "photo-1588359348347-9bc6cbbb689e"),
                new SeedProduct("Men Relaxed Cargo Trousers", "Durable twill cargo trousers with six utility pockets and tapered ankle silhouette.", "1999.00", 36, "photo-1624378439575-d8705ad7ae80"),
                new SeedProduct("Men Striped Chambray Shirt", "Yarn-dyed indigo chambray shirt featuring subtle vertical stripes and chest pocket.", "1549.00", 34, "photo-1596755094514-f87e34085b2c"),
                new SeedProduct("Men Olive Slim Chinos", "Enzyme-washed stretch cotton chinos in earthy olive green for office or weekend wear.", "1799.00", 48, "photo-1473966968600-fa801b869a1a"),
                new SeedProduct("Men Charcoal Denim Overshirt", "Heavyweight washed denim shacket with snap buttons and relaxed streetwear fit.", "2499.00", 28, "photo-1551028719-00167b16eac5"),
                new SeedProduct("Men Poplin Spread Collar Shirt", "Ultra-smooth 100% Giza cotton poplin shirt tailored for sharp all-day comfort.", "1749.00", 40, "photo-1602810318383-e386cc2a3ccf"),
                new SeedProduct("Men Textured Henley Tee", "Waffle-knit cotton Henley t-shirt with three-button placket and slim comfortable fit.", "899.00", 72, "photo-1588359348347-9bc6cbbb689e"),
                new SeedProduct("Men Stonewashed Straight Jeans", "Classic five-pocket straight-fit denim jeans crafted from soft breathable cotton.", "2099.00", 46, "photo-1542272604-787c3835535d"),
                new SeedProduct("Men Pleated Formal Trousers", "Crease-resistant poly-viscose formal trousers with tailored leg and side adjusters.", "1949.00", 35, "photo-1617137968427-85924c800a22"),
                new SeedProduct("Men Cuban Collar Resort Shirt", "Relaxed camp-collar cotton shirt designed for breezy summer comfort and clean drape.", "1299.00", 52, "photo-1516826957135-700dedea698c"),
                new SeedProduct("Men Everyday Twill Utility Shirt", "Structured workwear-inspired cotton twill shirt with twin chest flap pockets.", "1649.00", 33, "photo-1598033129183-c4f50c736f10"),
                new SeedProduct("Men Knit Crewneck Pullover", "Fine-gauge combed cotton pullover sweater with ribbed collar, cuffs, and hem.", "1849.00", 29, "photo-1578932750294-f5075e85f44a")
        );
    }

    private List<SeedProduct> womensProducts() {
        return List.of(
                new SeedProduct("Floral Wrap Maxi Dress", "Elegant bohemian floral wrap dress with flutter sleeves and flowing tiered skirt.", "2499.00", 35, "photo-1572804013309-59a88b7e92f1"),
                new SeedProduct("High-Rise Wide Leg Trousers", "Flattering high-waist pleated trousers crafted in flowing drape fabric in ivory.", "2199.00", 50, "photo-1509551388413-e18d0ac5d495"),
                new SeedProduct("Silk Touch Satin Blouse", "Luxurious champagne satin blouse with elegant neckline drape and gathered sleeves.", "1799.00", 40, "photo-1604176354204-9268737828e4"),
                new SeedProduct("Women Tailored Co-Ord Set", "Chic matching blazer and relaxed trouser co-ord set for effortless contemporary polish.", "3299.00", 26, "photo-1515886657613-9f3515b0c78f"),
                new SeedProduct("Women Ribbed Knit Midi Dress", "Figure-skimming ribbed cotton-blend midi dress with square neckline and side slit.", "2099.00", 38, "photo-1539008835657-9e8e9680c956"),
                new SeedProduct("Women Linen Relaxed Shirt", "Breezy button-front pure linen shirt with dropped shoulders and curved hem.", "1599.00", 46, "photo-1551488831-00ddcb6c6bd3"),
                new SeedProduct("Women Pleated A-Line Midi Skirt", "Flowing accordion-pleated midi skirt with comfortable concealed elastic waistband.", "1699.00", 42, "photo-1485968579580-b6d095142e6e"),
                new SeedProduct("Women Puff Sleeve Peplum Top", "Romantic square-neck cotton poplin top with puffed sleeves and flared waist.", "1299.00", 55, "photo-1564257631407-4deb1f99d992"),
                new SeedProduct("Women Tiered Summer Sundress", "Light cotton floral sundress with adjustable straps and airy ruffled tiers.", "1999.00", 44, "photo-1496747611176-843222e1e57c"),
                new SeedProduct("Women High-Waist Straight Jeans", "Vintage-wash high-rise rigid cotton denim jeans with flattering straight leg.", "2299.00", 48, "photo-1594633312681-425c7b97ccd1"),
                new SeedProduct("Women Polka Dot Chiffon Dress", "Lightweight georgette midi dress with tie waist belt and lined flared hem.", "2399.00", 32, "photo-1572804013309-59a88b7e92f1"),
                new SeedProduct("Women Belted Paperbag Trousers", "Tailored tapered trousers with high paperbag waist and matching fabric sash belt.", "1899.00", 39, "photo-1509551388413-e18d0ac5d495"),
                new SeedProduct("Women Draped V-Neck Camisole", "Silky soft bias-cut camisole top with delicate straps for layering or evening wear.", "999.00", 65, "photo-1604176354204-9268737828e4"),
                new SeedProduct("Women Cropped Tweed Jacket", "Textured boucle cropped jacket with pearl buttons and clean boxy silhouette.", "2899.00", 24, "photo-1515886657613-9f3515b0c78f"),
                new SeedProduct("Women Bodycon Knit Sweater Dress", "Soft fine-ribbed turtleneck midi dress crafted for warm autumn-to-winter styling.", "2449.00", 31, "photo-1539008835657-9e8e9680c956"),
                new SeedProduct("Women Oversized Poplin Tunic", "Crisp cotton longline tunic shirt with side slits and cuffed sleeves.", "1499.00", 45, "photo-1551488831-00ddcb6c6bd3"),
                new SeedProduct("Women Ruffled Wrap Blouse", "Feminine crossover wrap top in breathable viscose crepe with flutter cuffs.", "1349.00", 50, "photo-1564257631407-4deb1f99d992"),
                new SeedProduct("Women Boho Embroidered Maxi", "Flowing tiered maxi dress featuring tonal neckline embroidery and tasselled ties.", "2799.00", 28, "photo-1496747611176-843222e1e57c"),
                new SeedProduct("Women Mom-Fit Light Wash Jeans", "Relaxed tapered mom jeans in soft stretchable sky-blue denim.", "2149.00", 41, "photo-1594633312681-425c7b97ccd1"),
                new SeedProduct("Women Satin Midi Slip Skirt", "Fluid bias-cut satin midi skirt with soft elasticated waistband for effortless elegance.", "1649.00", 37, "photo-1485968579580-b6d095142e6e")
        );
    }

    private List<SeedProduct> kidsProducts() {
        return List.of(
                new SeedProduct("Kids Cotton Denim Overalls Set", "Soft pre-washed cotton denim dungaree set with playful striped tee for all-day comfort.", "1199.00", 45, "photo-1519238263530-99bdd11df2ea"),
                new SeedProduct("Kids Floral Party Frock", "Breathable pure cotton flared dress with ruffled sleeves, soft inner lining, and back buttons.", "1399.00", 35, "photo-1518831959646-742c3a14ebf7"),
                new SeedProduct("Kids Cozy Knit Co-Ord Set", "Skin-friendly combed cotton sweatshirt and jogger two-piece set with ribbed cuffs.", "1099.00", 55, "photo-1622290291468-a28f7a7dc6a8"),
                new SeedProduct("Kids Checkered Casual Shirt", "Soft 100% cotton plaid button-down shirt gentle on skin for everyday school or outings.", "849.00", 60, "photo-1503944583220-79d8926ad5e2"),
                new SeedProduct("Kids Pastel Cotton Romper", "Lightweight organic cotton romper with easy snap closures and breathable short sleeves.", "799.00", 65, "photo-1522771930-78848d9293e8"),
                new SeedProduct("Kids Stretch Denim Jogger Jeans", "Pull-on elasticated waistband kids jeans designed for active movement and durability.", "999.00", 50, "photo-1519238263530-99bdd11df2ea"),
                new SeedProduct("Kids Tulle Birthday Dress", "Soft cotton-lined layered tulle party dress with satin waist ribbon.", "1699.00", 28, "photo-1518831959646-742c3a14ebf7"),
                new SeedProduct("Kids Striped Hoodie & Track Set", "Warm fleece-lined hoodie and track pant combo for playful outdoor mornings.", "1299.00", 42, "photo-1622290291468-a28f7a7dc6a8"),
                new SeedProduct("Kids Polo & Chino Short Set", "Breathable pique polo tee paired with soft cotton chino shorts for sunny days.", "1049.00", 48, "photo-1503944583220-79d8926ad5e2"),
                new SeedProduct("Kids Printed Cotton Pyjama Set", "Ultra-soft combed cotton full-sleeve nightsuit set for peaceful bedtime comfort.", "749.00", 70, "photo-1522771930-78848d9293e8"),
                new SeedProduct("Kids Classic Denim Jacket", "Soft stonewashed kids denim jacket with easy snap-button front and twin chest pockets.", "1499.00", 30, "photo-1519238263530-99bdd11df2ea"),
                new SeedProduct("Kids Smocked Floral Sundress", "Elastic smocked bodice cotton dress with flutter straps for effortless summer wear.", "1149.00", 38, "photo-1518831959646-742c3a14ebf7"),
                new SeedProduct("Kids Graphic Cotton Tee Pack", "Soft breathable round-neck kids graphic t-shirt crafted from bio-washed cotton.", "599.00", 85, "photo-1622290291468-a28f7a7dc6a8"),
                new SeedProduct("Kids Linen Festive Kurta Set", "Comfortable cotton-linen kids kurta with soft drawstring pyjama for family celebrations.", "1349.00", 34, "photo-1503944583220-79d8926ad5e2"),
                new SeedProduct("Kids Cable Knit Cardigan", "Cozy soft-touch knitted button cardigan ideal for mild winter layering.", "1249.00", 36, "photo-1522771930-78848d9293e8"),
                new SeedProduct("Kids Cargo Play Pants", "Durable cotton twill cargo joggers with reinforced knees and stretchy ankle cuffs.", "949.00", 52, "photo-1519238263530-99bdd11df2ea"),
                new SeedProduct("Kids Polka Tiered Party Gown", "Flared ankle-length kids occasion dress with breathable cotton lining.", "1799.00", 24, "photo-1518831959646-742c3a14ebf7"),
                new SeedProduct("Kids French Terry Sweatshirt", "Lightweight crewneck pullover sweatshirt with soft brushed interior.", "899.00", 58, "photo-1622290291468-a28f7a7dc6a8"),
                new SeedProduct("Kids Oxford Smart Shirt", "Crisp cotton button-down shirt tailored for birthdays and school events.", "899.00", 44, "photo-1503944583220-79d8926ad5e2"),
                new SeedProduct("Kids Hooded Zip-Up Fleece", "Warm zip-front kids hoodie with kangaroo pockets and soft jersey hood lining.", "1199.00", 40, "photo-1522771930-78848d9293e8")
        );
    }

    private List<SeedProduct> ethnicProducts() {
        return List.of(
                new SeedProduct("Embroidered Chanderi Kurta Set", "Handcrafted festive Kurta pajama set with intricate neckline thread embroidery in royal blue.", "3999.00", 25, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Anarkali Silk Suit with Dupatta", "Pure Banarasi zari border Anarkali ensemble with matching organza dupatta in ruby red.", "5499.00", 20, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Lucknowi Chikankari Cotton Kurta", "Breathable hand-embroidered pastel cotton straight kurta with delicate floral motifs.", "2299.00", 40, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Banarasi Kanjivaram Festive Saree", "Lustrous woven silk-blend saree featuring rich zari pallu and unstitched blouse piece.", "4999.00", 18, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Festive Mirror-Work Kurta Pyjama", "Regal silk-blend festive kurta adorned with subtle mirror accents and churidar.", "3499.00", 28, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Zari Embroidered Lehenga Choli", "Flared festive lehenga set with detailed blouse embroidery and sheer net dupatta.", "6499.00", 15, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Men Nehru Jacket & Kurta Combo", "Tailored textured jacquard Nehru waistcoat paired with crisp cotton kurta.", "3799.00", 24, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Bandhani Printed Georgette Suit", "Vibrant traditional Bandhani print straight kurta with palazzo and matching dupatta.", "2899.00", 34, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Men Raw Silk Pathani Set", "Classic collared Pathani kurta and salwar crafted in smooth breathable silk-cotton.", "2999.00", 30, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Organza Floral Handpainted Saree", "Feather-light sheer organza saree with delicate floral print and scalloped borders.", "4299.00", 22, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Ivory Gold Foil Print Kurta", "Minimalist festive cotton kurta highlighted with subtle metallic gold motif prints.", "1899.00", 45, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Velvet Zardozi Sharara Set", "Rich jewel-toned short kurti paired with flared sharara pants and bordered dupatta.", "4799.00", 19, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Men Jacquard Wedding Sherwani", "Regal tailored mandarin-collar festive sherwani with antique buttons and stole.", "6999.00", 12, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Chanderi Block Print Palazzo Set", "Artisan wooden block-printed cotton-silk kurta with wide flared palazzo trousers.", "2699.00", 36, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Pastel Linen Festive Long Kurta", "Breathable slub-linen kurta with wooden buttons for daytime pujas and gatherings.", "1799.00", 42, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Gota Patti Festive Anarkali Gown", "Floor-length flared ethnic gown accented with shimmering gota patti trim.", "4499.00", 21, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Men Pintuck Cotton Kurta", "Refined straight kurta featuring crisp front pintucks and mandarin collar.", "1699.00", 44, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Silk Brocade Ethnic Cape Set", "Contemporary ethnic fusion crop top, draped dhoti skirt, and brocade shrug.", "5199.00", 16, "photo-1610030469983-98e550d6193c"),
                new SeedProduct("Indigo Ajrakh Cotton Kurta Set", "Hand-crafted Ajrakh geometric print cotton kurta paired with tapered ethnic pants.", "2499.00", 32, "photo-1583391733956-3750e0ff4e8b"),
                new SeedProduct("Phulkari Embroidered Dupatta Suit", "Classic three-piece cotton salwar suit highlighted by colourful Phulkari dupatta.", "3199.00", 27, "photo-1610030469983-98e550d6193c")
        );
    }

    private List<SeedProduct> hoodiesAndTeesProducts() {
        return List.of(
                new SeedProduct("Heavyweight Oversized Hoodie", "450 GSM organic French Terry oversized streetwear hoodie in deep charcoal melange.", "2299.00", 75, "photo-1556905055-8f358a7a47b2"),
                new SeedProduct("Acid-Wash Graphic Tee", "Heavy-wash vintage mineral tee with distressed typography graphics and dropped shoulders.", "999.00", 120, "photo-1521572267360-ee0c2909d518"),
                new SeedProduct("Utility Cargo Joggers", "Multi-pocket tactical streetwear cargo pants with elasticated cuffed ankles.", "2499.00", 40, "photo-1624378439575-d8705ad7ae80"),
                new SeedProduct("Essential Fleece Zip Hoodie", "Soft brushed cotton-fleece zip hoodie with metal zipper and kangaroo pockets.", "1999.00", 65, "photo-1556821840-3a63f95609a7"),
                new SeedProduct("Minimalist Heavyweight Box Tee", "260 GSM combed cotton boxy t-shirt with thick ribbed mock neck.", "899.00", 95, "photo-1576566588028-4147f3842f27"),
                new SeedProduct("Retro Print Drop-Shoulder Tee", "Relaxed fit graphic t-shirt printed with soft water-based crack-free inks.", "949.00", 88, "photo-1503342217505-b0a15ec3261c"),
                new SeedProduct("Classic Everyday Crew Tee", "Ultra-soft bio-washed 100% cotton everyday t-shirt in breathable regular fit.", "699.00", 110, "photo-1523381210434-271e8be1f52b"),
                new SeedProduct("Colorblock Streetwear Hoodie", "Bold two-tone panelled hoodie crafted in warm French Terry cotton.", "2199.00", 52, "photo-1556905055-8f358a7a47b2"),
                new SeedProduct("Oversized Tie-Dye Lounge Tee", "Artisan spiral tie-dye pure cotton tee in relaxed unisex streetwear cut.", "1099.00", 64, "photo-1521572267360-ee0c2909d518"),
                new SeedProduct("Parachute Relaxed Street Pants", "Lightweight nylon-cotton parachute trousers with adjustable toggle hems.", "2299.00", 38, "photo-1624378439575-d8705ad7ae80"),
                new SeedProduct("Varsity Crest Pullover Hoodie", "Collegiate-inspired chenille patch hoodie with double-lined drawstring hood.", "2399.00", 44, "photo-1556821840-3a63f95609a7"),
                new SeedProduct("Striped Breton Cotton Tee", "Yarn-dyed horizontal striped long-sleeve tee in soft 240 GSM jersey.", "1149.00", 58, "photo-1576566588028-4147f3842f27"),
                new SeedProduct("Urban Back-Print Oversized Tee", "Statement back-print streetwear t-shirt with relaxed sleeves and pre-shrunk finish.", "1049.00", 76, "photo-1503342217505-b0a15ec3261c"),
                new SeedProduct("3-Pack Basic Cotton Tees", "Essential crew-neck t-shirt trio in white, black, and heather grey.", "1499.00", 80, "photo-1523381210434-271e8be1f52b"),
                new SeedProduct("Cropped Boxy Street Sweatshirt", "Soft loopback cotton sweatshirt featuring raw-edge drop shoulders.", "1699.00", 49, "photo-1556905055-8f358a7a47b2"),
                new SeedProduct("Distressed Vintage Wash Hoodie", "Sun-faded enzyme-washed hoodie with tonal embroidery and heavy ribbed trims.", "2499.00", 35, "photo-1556821840-3a63f95609a7"),
                new SeedProduct("Ribbed Mock-Neck Long Sleeve", "Sleek stretch-cotton mock-neck tee ideal for solo wear or layered street looks.", "1199.00", 60, "photo-1576566588028-4147f3842f27"),
                new SeedProduct("Skate Fit Graphic Raglan Tee", "Contrast raglan sleeve cotton t-shirt with retro skate club emblem.", "999.00", 70, "photo-1503342217505-b0a15ec3261c"),
                new SeedProduct("Fleece Relaxed Sweatpants", "Cozy brushed-fleece lounge joggers with deep side pockets and drawstring waist.", "1599.00", 62, "photo-1624378439575-d8705ad7ae80"),
                new SeedProduct("Garment-Dyed Pocket T-Shirt", "Rich pigment-dyed soft cotton tee finished with single chest patch pocket.", "849.00", 90, "photo-1521572267360-ee0c2909d518")
        );
    }

    private List<SeedProduct> winterProducts() {
        return List.of(
                new SeedProduct("Puffer Bomber Jacket", "Insulated windproof and water-resistant quilted winter puffer jacket in storm black.", "4299.00", 30, "photo-1544441893-675973e31985"),
                new SeedProduct("Cashmere Blend Trench Coat", "Double-breasted long woolen trench coat with horn buttons and waist tie in camel beige.", "6999.00", 15, "photo-1591047139829-d91aecb6caea"),
                new SeedProduct("Sherpa Lined Corduroy Jacket", "Warm wide-wale corduroy trucker jacket lined with plush faux-shearling fleece.", "3899.00", 24, "photo-1548883354-94bcfe321cbb"),
                new SeedProduct("Winter Quilted Hooded Parka", "Longline insulated winter parka with storm flap, fleece pockets, and detachable hood.", "5299.00", 18, "photo-1512436991641-6745cdb1723f"),
                new SeedProduct("Chunky Cable Knit Sweater", "Soft merino-wool blend cable-knit winter sweater with cozy ribbed turtleneck.", "2699.00", 34, "photo-1434389677669-e08b4cac3105"),
                new SeedProduct("Tailored Wool Overcoat", "Single-breasted structured wool-blend overcoat ideal for formal winter layering.", "5999.00", 16, "photo-1578932750294-f5075e85f44a"),
                new SeedProduct("Sleeveless Quilted Winter Vest", "Lightweight packable thermal gilet designed for easy layering over hoodies or shirts.", "2199.00", 40, "photo-1544441893-675973e31985"),
                new SeedProduct("Belted Longline Wool Coat", "Refined wrap-front brushed wool coat with wide lapel collar and waist belt.", "6499.00", 14, "photo-1591047139829-d91aecb6caea"),
                new SeedProduct("Fleece High-Neck Zip Jacket", "Ultra-warm polar fleece zip-up winter jacket with wind-blocking stand collar.", "2399.00", 45, "photo-1548883354-94bcfe321cbb"),
                new SeedProduct("Alpine Windcheater Shell Jacket", "Water-repellent breathable shell jacket with taped seams and packable hood.", "3499.00", 28, "photo-1512436991641-6745cdb1723f"),
                new SeedProduct("Nordic Jacquard Knit Cardigan", "Cozy button-front winter cardigan woven with classic geometric Nordic patterns.", "2899.00", 26, "photo-1434389677669-e08b4cac3105"),
                new SeedProduct("Biker Faux-Leather Winter Jacket", "Structured matte faux-leather moto jacket with zip cuffs and warm quilted lining.", "4599.00", 22, "photo-1551028719-00167b16eac5"),
                new SeedProduct("Checked Wool Shacket", "Heavy brushed wool-blend overshirt jacket for crisp autumn and winter evenings.", "2999.00", 31, "photo-1578932750294-f5075e85f44a"),
                new SeedProduct("Matte Olive Down Puffer", "High-loft feather-free insulated puffer coat built for sub-10°C winter warmth.", "4799.00", 20, "photo-1544441893-675973e31985"),
                new SeedProduct("Double-Breasted Pea Coat", "Timeless navy wool-blend pea coat with anchor buttons and deep handwarmer pockets.", "5499.00", 17, "photo-1591047139829-d91aecb6caea"),
                new SeedProduct("Thermal Waffle Knit Pullover", "Soft heavy-knit winter pullover with raglan sleeves and breathable warmth.", "1999.00", 38, "photo-1434389677669-e08b4cac3105"),
                new SeedProduct("Suede Trim Flight Bomber", "Classic MA-1 winter bomber jacket with ribbed storm cuffs and utility sleeve pocket.", "3999.00", 25, "photo-1548883354-94bcfe321cbb"),
                new SeedProduct("Reversible Quilted Winter Jacket", "Two-looks-in-one reversible insulated jacket with water-resistant matte shell.", "3799.00", 29, "photo-1512436991641-6745cdb1723f"),
                new SeedProduct("Cashmere Feel Turtleneck Knit", "Lightweight yet insulating fine-knit turtleneck sweater for sleek winter layering.", "2499.00", 36, "photo-1578932750294-f5075e85f44a"),
                new SeedProduct("Cropped Hooded Puffer Jacket", "Trendy high-neck cropped puffer coat with adjustable bungee hem and plush fill.", "3699.00", 32, "photo-1544441893-675973e31985")
        );
    }

    private void seedReviewsForProduct(Product product) {
        String[][] templates = {
                {"Aarav Mehta", "5", "Value for money & great fitting", "Fabric feels soft and breathable. Stitching and finish look premium, fits true to size.", "18"},
                {"Priya Sharma", "5", "Exactly like the photos", "Loved the colour and fall of the material. Delivered fast and looks super stylish.", "11"},
                {"Rohan Verma", "4", "Comfortable for daily wear", "Nice texture and clean cut. After wash also the colour and shape stayed intact.", "6"}
        };
        List<ProductReview> reviews = new ArrayList<>();
        for (String[] t : templates) {
            reviews.add(new ProductReview(
                    product,
                    null,
                    t[0],
                    Integer.parseInt(t[1]),
                    t[2],
                    t[3],
                    true,
                    Integer.parseInt(t[4])
            ));
        }
        productReviewRepository.saveAll(reviews);
    }

    private List<String> generateProductAngles(String baseUrl) {
        return Arrays.asList(
                baseUrl + "?auto=format&fit=crop&w=1000&q=85",
                baseUrl + "?auto=format&fit=crop&crop=top,center&w=1000&h=1200&q=85",
                baseUrl + "?auto=format&fit=crop&crop=center&w=1000&h=1200&q=85",
                baseUrl + "?auto=format&fit=crop&crop=bottom,center&w=1000&h=1200&q=85",
                baseUrl + "?auto=format&fit=crop&crop=faces,top&w=900&h=1100&q=85"
        );
    }

    private void createProduct(String name, String desc, BigDecimal price, int stock, Category category, List<String> imgUrls) {
        // Set size-stock JSON up front and write size rows directly: the old
        // path re-saved the product and queried for existing sizes per product,
        // which is many extra round trips on a remote database.
        Map<String, Integer> sizeMap = productSizeService.buildEvenDistribution(category.getCategoryName(), stock);
        Product p = new Product(name, desc, price, stock, category);
        p.setSizeStockJson(productSizeService.toJson(sizeMap));
        Product saved = productRepository.save(p);

        List<ProductImage> imageEntities = new ArrayList<>();
        for (String url : imgUrls) {
            imageEntities.add(new ProductImage(saved, url));
        }
        productImageRepository.saveAll(imageEntities);
        saved.setImages(imageEntities);

        List<ProductSize> sizeRows = new ArrayList<>();
        sizeMap.forEach((size, sizeStock) -> sizeRows.add(new ProductSize(saved, size, sizeStock)));
        productSizeRepository.saveAll(sizeRows);
    }
}
