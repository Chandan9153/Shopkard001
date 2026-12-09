package com.urbanthreads.ecommerce.service;

import com.urbanthreads.ecommerce.dto.AddressRequest;
import com.urbanthreads.ecommerce.dto.AddressResponse;
import com.urbanthreads.ecommerce.entity.SavedAddress;
import com.urbanthreads.ecommerce.entity.User;
import com.urbanthreads.ecommerce.repository.SavedAddressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class AddressService {

    private final SavedAddressRepository savedAddressRepository;
    private final AuthService authService;

    public AddressService(SavedAddressRepository savedAddressRepository, AuthService authService) {
        this.savedAddressRepository = savedAddressRepository;
        this.authService = authService;
    }

    @Transactional(readOnly = true)
    public List<AddressResponse> getUserAddresses(String username) {
        User user = authService.getUserByUsername(username);
        return savedAddressRepository.findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(user.getUserId())
                .stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public AddressResponse createAddress(String username, AddressRequest request) {
        User user = authService.getUserByUsername(username);
        SavedAddress saved = persistAddress(user, new SavedAddress(), request);
        return toResponse(saved);
    }

    @Transactional
    public AddressResponse updateAddress(String username, Long addressId, AddressRequest request) {
        User user = authService.getUserByUsername(username);
        SavedAddress existing = savedAddressRepository.findByIdAndUser_UserId(addressId, user.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Saved address not found"));
        SavedAddress saved = persistAddress(user, existing, request);
        return toResponse(saved);
    }

    @Transactional
    public void deleteAddress(String username, Long addressId) {
        User user = authService.getUserByUsername(username);
        SavedAddress existing = savedAddressRepository.findByIdAndUser_UserId(addressId, user.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Saved address not found"));
        boolean wasDefault = existing.isDefault();
        savedAddressRepository.delete(existing);

        if (wasDefault) {
            List<SavedAddress> remaining = savedAddressRepository
                    .findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(user.getUserId());
            if (!remaining.isEmpty()) {
                remaining.get(0).setDefault(true);
                savedAddressRepository.save(remaining.get(0));
            }
        }
    }

    @Transactional
    public AddressResponse setDefaultAddress(String username, Long addressId) {
        User user = authService.getUserByUsername(username);
        SavedAddress target = savedAddressRepository.findByIdAndUser_UserId(addressId, user.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("Saved address not found"));
        clearDefaultForUser(user.getUserId());
        target.setDefault(true);
        return toResponse(savedAddressRepository.save(target));
    }

    @Transactional
    public ResolvedOrderAddress resolveForOrder(User user, Long addressId, AddressRequest inline, boolean saveIfNew) {
        if (addressId != null) {
            SavedAddress addr = savedAddressRepository.findByIdAndUser_UserId(addressId, user.getUserId())
                    .orElseThrow(() -> new IllegalArgumentException("Selected delivery address not found"));
            return new ResolvedOrderAddress(
                    addr.getFullName(),
                    addr.getPhone(),
                    addr.getPinCode(),
                    addr.getArea(),
                    addr.getDistrict(),
                    addr.getState(),
                    addr.getCountry(),
                    addr.getFullAddress()
            );
        }

        if (inline != null && hasAnyAddressField(inline)) {
            ValidatedFields fields = validateFields(user, inline);
            if (saveIfNew) {
                persistAddress(user, new SavedAddress(), inline);
            }
            return new ResolvedOrderAddress(
                    fields.fullName(),
                    fields.phone(),
                    fields.pinCode(),
                    fields.area(),
                    fields.district(),
                    fields.state(),
                    fields.country(),
                    fields.fullAddress()
            );
        }

        return null;
    }

    private SavedAddress persistAddress(User user, SavedAddress target, AddressRequest request) {
        ValidatedFields fields = validateFields(user, request);
        List<SavedAddress> existingList = savedAddressRepository
                .findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(user.getUserId());

        boolean makeDefault = Boolean.TRUE.equals(request.getIsDefault()) || existingList.isEmpty();
        if (makeDefault) {
            for (SavedAddress other : existingList) {
                if (target.getId() == null || !other.getId().equals(target.getId())) {
                    other.setDefault(false);
                    savedAddressRepository.save(other);
                }
            }
        }

        target.setUser(user);
        target.setLabel(fields.label());
        target.setFullName(fields.fullName());
        target.setPhone(fields.phone());
        target.setPinCode(fields.pinCode());
        target.setArea(fields.area());
        target.setDistrict(fields.district());
        target.setState(fields.state());
        target.setCountry(fields.country());
        target.setFullAddress(fields.fullAddress());
        target.setDefault(makeDefault);

        return savedAddressRepository.save(target);
    }

    private void clearDefaultForUser(Long userId) {
        List<SavedAddress> list = savedAddressRepository.findByUser_UserIdOrderByIsDefaultDescUpdatedAtDesc(userId);
        for (SavedAddress a : list) {
            if (a.isDefault()) {
                a.setDefault(false);
                savedAddressRepository.save(a);
            }
        }
    }

    private boolean hasAnyAddressField(AddressRequest req) {
        return isNonBlank(req.getPinCode()) || isNonBlank(req.getDistrict())
                || isNonBlank(req.getState()) || isNonBlank(req.getFullAddress());
    }

    private ValidatedFields validateFields(User user, AddressRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("Delivery address details are required");
        }
        String pin = req.getPinCode() == null ? "" : req.getPinCode().trim();
        if (!pin.matches("\\d{6}")) {
            throw new IllegalArgumentException("PIN code must be exactly 6 numeric digits");
        }
        String district = trimOrEmpty(req.getDistrict());
        if (district.isEmpty()) {
            throw new IllegalArgumentException("District / City is required");
        }
        String state = trimOrEmpty(req.getState());
        if (state.isEmpty()) {
            throw new IllegalArgumentException("State is required");
        }
        String fullAddress = trimOrEmpty(req.getFullAddress());
        if (fullAddress.isEmpty()) {
            throw new IllegalArgumentException("Full street address is required");
        }
        String area = trimOrEmpty(req.getArea());
        String country = trimOrEmpty(req.getCountry());
        if (country.isEmpty()) {
            country = "India";
        }
        String fullName = trimOrEmpty(req.getFullName());
        if (fullName.isEmpty()) {
            fullName = user.getUsername();
        }
        String phone = normalizeAndRequirePhone(req.getPhone());
        String label = trimOrEmpty(req.getLabel());
        if (label.isEmpty()) {
            label = "Home";
        }
        return new ValidatedFields(label, fullName, phone, pin, area, district, state, country, fullAddress);
    }

    @Transactional
    public void backfillPhoneIfBlank(Long userId, Long addressId, String normalizedPhone) {
        if (userId == null || addressId == null || !isNonBlank(normalizedPhone)) return;
        savedAddressRepository.findByIdAndUser_UserId(addressId, userId).ifPresent(addr -> {
            if (!isNonBlank(addr.getPhone())) {
                addr.setPhone(normalizedPhone);
                savedAddressRepository.save(addr);
            }
        });
    }

    public static String normalizeAndRequirePhone(String rawPhone) {
        String digits = rawPhone == null ? "" : rawPhone.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (!digits.matches("\\d{10}")) {
            throw new IllegalArgumentException("Valid 10-digit mobile number is required");
        }
        return digits;
    }

    private String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean isNonBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private AddressResponse toResponse(SavedAddress entity) {
        return new AddressResponse(
                entity.getId(),
                entity.getLabel(),
                entity.getFullName(),
                entity.getPhone(),
                entity.getPinCode(),
                entity.getArea(),
                entity.getDistrict(),
                entity.getState(),
                entity.getCountry(),
                entity.getFullAddress(),
                entity.isDefault(),
                entity.getUpdatedAt()
        );
    }

    private record ValidatedFields(
            String label, String fullName, String phone, String pinCode,
            String area, String district, String state, String country, String fullAddress) {}

    public record ResolvedOrderAddress(
            String fullName, String phone, String pinCode, String area,
            String district, String state, String country, String fullAddress) {}
}
