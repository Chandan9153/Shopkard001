package com.urbanthreads.ecommerce.config;

import com.urbanthreads.ecommerce.entity.Faq;
import com.urbanthreads.ecommerce.repository.FaqRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@Order(2)
public class FaqSeeder implements CommandLineRunner {

    private final FaqRepository faqRepository;

    public FaqSeeder(FaqRepository faqRepository) {
        this.faqRepository = faqRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (faqRepository.count() > 0) {
            return;
        }
        faqRepository.saveAll(List.of(
                new Faq(
                        "What is your return and refund policy?",
                        "ShopKart offers a 7-day easy return and exchange policy for unworn apparel with original tags intact. Refunds are processed within 3-5 business days after doorstep pickup.",
                        "return,returns,refund,exchange,replace,policy,damaged,defective",
                        "RETURN_REFUND"
                ),
                new Faq(
                        "How do I choose my clothing size?",
                        "Adult clothing is available in XS, S, M, L, XL, and XXL with a true-to-size regular fit. Kids apparel is sized by age group (2-3Y, 4-5Y, 6-7Y, 8-9Y, 10-12Y). You can pick your size on any product modal before adding to bag.",
                        "size,sizes,sizing,fit,chart,measurement,measurements,size help",
                        "SIZE_HELP"
                ),
                new Faq(
                        "What payment methods and COD options are supported?",
                        "You can pay via Razorpay Online (UPI, Credit/Debit Cards, Net Banking) or Cash on Delivery (COD). Every order uses checkout Email OTP verification and includes a downloadable PDF payment slip.",
                        "payment,payments,pay,cod,cash on delivery,razorpay,upi,card,coupon,slip",
                        "PAYMENT_COD"
                ),
                new Faq(
                        "What are the delivery charges and shipping time?",
                        "Orders typically arrive within 4-5 business days across India. Shipping is FREE on orders of Rs. 1999 or above (Rs. 99 below Rs. 1999). Enter your 6-digit PIN code on any product page or at checkout to check area availability.",
                        "delivery,shipping,ship,charges,charge,pincode,pin code,days,arrive,when",
                        "DELIVERY"
                ),
                new Faq(
                        "How can I contact ShopKart customer support?",
                        "Our customer support team is here to help! Email support@shopkart.com, check My Orders for PDF payment slips & tracking, or type your question here so our team can review it.",
                        "support,help,contact,customer care,agent,complaint,issue,talk,human",
                        "SUPPORT"
                )
        ));
    }
}
