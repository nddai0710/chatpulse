package vn.daijava.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.daijava.common.UserStatus;
import vn.daijava.common.UserType;
import vn.daijava.controller.request.ResendVerificationRequest;
import vn.daijava.controller.request.UserCreationRequest;
import vn.daijava.controller.request.UserPasswordRequest;
import vn.daijava.controller.request.UserUpdateRequest;
import vn.daijava.controller.request.VerifyEmailRequest;
import vn.daijava.controller.response.UserPageResponse;
import vn.daijava.controller.response.UserResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.exception.ResourceNotFoundException;
import vn.daijava.model.Role;
import vn.daijava.model.UserEntity;
import vn.daijava.model.UserHasRole;
import vn.daijava.repository.RoleRepository;
import vn.daijava.repository.UserHasRoleRepository;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.EmailService;
import vn.daijava.service.UserService;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@Slf4j(topic = "USER-SERVICE")
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserHasRoleRepository userHasRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.email.otp-expiry-minutes:10}")
    private int otpExpiryMinutes = 10;

    @Override
    public UserPageResponse findAll(String keyword, String sort, int page, int size) {
        log.info("findAll users");

        Sort.Order order = new Sort.Order(Sort.Direction.ASC, "id");
        if (StringUtils.hasLength(sort)) {
            Pattern pattern = Pattern.compile("(\\w+?)(:)(.*)");
            Matcher matcher = pattern.matcher(sort);
            if (matcher.find()) {
                String columnName = matcher.group(1);
                if (matcher.group(3).equalsIgnoreCase("asc")) {
                    order = new Sort.Order(Sort.Direction.ASC, columnName);
                } else {
                    order = new Sort.Order(Sort.Direction.DESC, columnName);
                }
            }
        }

        int pageNo = 0;
        if (page > 0) {
            pageNo = page - 1;
        }

        Pageable pageable = PageRequest.of(pageNo, size, Sort.by(order));
        Page<UserEntity> entityPage;

        if (StringUtils.hasLength(keyword)) {
            String normalized = keyword.trim();
            if (normalized.startsWith("@")) {
                normalized = normalized.substring(1).trim();
            }
            if (StringUtils.hasLength(normalized)) {
                entityPage = userRepository.searchByKeyword("%" + normalized.toLowerCase(Locale.ROOT) + "%", pageable);
            } else {
                entityPage = userRepository.findAll(pageable);
            }
        } else {
            entityPage = userRepository.findAll(pageable);
        }

        return getUserPageResponse(page, size, entityPage);
    }

    @Override
    public UserPageResponse searchActiveUsers(String keyword, int page, int size) {
        int pageNo = page > 0 ? page - 1 : 0;
        Pageable pageable = PageRequest.of(pageNo, size, Sort.by(Sort.Direction.ASC, "id"));
        String normalized = keyword == null ? "" : keyword.trim();
        if (normalized.startsWith("@")) {
            normalized = normalized.substring(1).trim();
        }
        Page<UserEntity> entityPage = StringUtils.hasLength(normalized)
                ? userRepository.searchByKeyword("%" + normalized.toLowerCase(Locale.ROOT) + "%", pageable)
                : userRepository.findAllByStatus(UserStatus.ACTIVE, pageable);
        return getUserPageResponse(page, size, entityPage);
    }

    @Override
    public UserResponse findById(Long id) {
        log.info("Find User by id: {}", id);
        UserEntity userEntity = getUserEntity(id);

        return UserResponse.builder()
                .id(userEntity.getId())
                .firstName(userEntity.getFirstName())
                .lastName(userEntity.getLastName())
                .gender(userEntity.getGender())
                .birthday(userEntity.getBirthday())
                .username(userEntity.getUsername())
                .email(userEntity.getEmail())
                .phone(userEntity.getPhone())
                .avatarUrl(userEntity.getAvatarUrl())
                .lastSeenAt(userEntity.getLastSeenAt())
                .build();
    }

    @Override
    public UserResponse findByUsername(String username) {
        log.info("Find User by username: {}", username);
        UserEntity user = userRepository.findByUsername(username);
        if (user == null) {
            throw new ResourceNotFoundException("Không tìm thấy người dùng với tên đăng nhập: " + username);
        }
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .gender(user.getGender())
                .birthday(user.getBirthday())
                .username(user.getUsername())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .lastSeenAt(user.getLastSeenAt())
                .build();
    }

    @Override
    public UserResponse findByEmail(String email) {
        log.info("Find User by email: {}", email);
        UserEntity user = userRepository.findByEmail(email);
        if (user == null) {
            throw new ResourceNotFoundException("Không tìm thấy người dùng với email: " + email);
        }
        return UserResponse.builder()
                .id(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .gender(user.getGender())
                .birthday(user.getBirthday())
                .username(user.getUsername())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .lastSeenAt(user.getLastSeenAt())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long save(UserCreationRequest req) {
        log.info("Saving user: {}", req);

        UserEntity userByEmail = userRepository.findByEmail(req.getEmail());
        if (userByEmail != null) {
            throw new InvalidDataException("Email " + req.getEmail() + " đã được sử dụng");
        }

        UserEntity userByUsername = userRepository.findByUsername(req.getUsername());
        if (userByUsername != null) {
            throw new InvalidDataException("Tên đăng nhập " + req.getUsername() + " đã tồn tại");
        }

        UserEntity user = new UserEntity();
        user.setFirstName(req.getFirstName());
        user.setLastName(req.getLastName());
        user.setGender(req.getGender());
        user.setBirthday(req.getBirthday());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());
        user.setUsername(req.getUsername());
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setType(req.getType() != null ? req.getType() : UserType.User);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);

        UserEntity result = userRepository.save(user);
        assignDefaultUserRole(result);
        return result.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> registerWithEmailVerification(UserCreationRequest req) {
        log.info("Registering user with email verification: {}", req.getUsername());

        String normalizedEmail = emailService.validateRealEmail(req.getEmail());
        String normalizedUsername = req.getUsername().trim();

        UserEntity userByEmail = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        UserEntity userByUsername = userRepository.findByUsername(normalizedUsername);

        if (userByEmail != null && (Boolean.TRUE.equals(userByEmail.getEmailVerified()) || userByEmail.getStatus() == UserStatus.ACTIVE)) {
            throw new InvalidDataException("Email này đã được đăng ký tài khoản");
        }

        if (userByUsername != null && (userByEmail == null || !userByUsername.getId().equals(userByEmail.getId()))) {
            throw new InvalidDataException("Tên đăng nhập " + normalizedUsername + " đã tồn tại");
        }

        boolean isReusingPending = userByEmail != null;
        UserEntity user = isReusingPending ? userByEmail : new UserEntity();
        user.setFirstName(req.getFirstName().trim());
        user.setLastName(req.getLastName().trim());
        user.setGender(req.getGender());
        user.setBirthday(req.getBirthday());
        user.setEmail(normalizedEmail);
        user.setPhone(req.getPhone());
        user.setUsername(normalizedUsername);
        user.setPassword(passwordEncoder.encode(req.getPassword()));
        user.setType(UserType.User);
        user.setStatus(UserStatus.NONE);
        user.setEmailVerified(false);

        String otpCode = generateOtpCode();
        user.setVerificationCode(otpCode);
        user.setVerificationCodeExpiresAt(Date.from(Instant.now().plusSeconds(otpExpiryMinutes * 60L)));

        UserEntity saved = userRepository.save(user);
        if (!isReusingPending) {
            assignDefaultUserRole(saved);
        }

        String displayName = (saved.getFirstName() + " " + saved.getLastName()).trim();
        emailService.sendVerificationOtp(normalizedEmail, displayName, otpCode);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", saved.getId());
        payload.put("username", saved.getUsername());
        payload.put("email", normalizedEmail);
        payload.put("verificationRequired", true);
        return payload;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verifyEmail(VerifyEmailRequest req) {
        String normalizedEmail = req.getEmail().trim().toLowerCase(Locale.ROOT);
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản với email này"));

        if (Boolean.TRUE.equals(user.getEmailVerified()) && user.getStatus() == UserStatus.ACTIVE) {
            return;
        }

        String submittedCode = req.getCode().trim();
        if (user.getVerificationCode() == null || !user.getVerificationCode().equals(submittedCode)) {
            throw new InvalidDataException("Mã OTP không chính xác. Vui lòng kiểm tra lại.");
        }

        if (user.getVerificationCodeExpiresAt() == null || user.getVerificationCodeExpiresAt().before(new Date())) {
            throw new InvalidDataException("Mã OTP đã hết hạn. Vui lòng yêu cầu gửi lại mã mới.");
        }

        user.setEmailVerified(true);
        user.setStatus(UserStatus.ACTIVE);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiresAt(null);
        userRepository.save(user);
        log.info("Verified email for user: {} ({})", user.getUsername(), normalizedEmail);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resendVerificationCode(ResendVerificationRequest req) {
        String normalizedEmail = emailService.validateRealEmail(req.getEmail());
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản đăng ký với email này"));

        if (Boolean.TRUE.equals(user.getEmailVerified()) && user.getStatus() == UserStatus.ACTIVE) {
            throw new InvalidDataException("Email này đã được xác thực. Bạn có thể đăng nhập ngay.");
        }

        String otpCode = generateOtpCode();
        user.setVerificationCode(otpCode);
        user.setVerificationCodeExpiresAt(Date.from(Instant.now().plusSeconds(otpExpiryMinutes * 60L)));
        userRepository.save(user);

        String displayName = (user.getFirstName() + " " + user.getLastName()).trim();
        emailService.sendVerificationOtp(normalizedEmail, displayName, otpCode);
    }

    private void assignDefaultUserRole(UserEntity user) {
        Role userRole = roleRepository.findByName("User").orElseGet(() -> {
            Role role = new Role();
            role.setName("User");
            role.setDescription("Standard user role");
            return roleRepository.save(role);
        });

        UserHasRole userHasRole = UserHasRole.builder()
                .user(user)
                .role(userRole)
                .build();
        userHasRoleRepository.save(userHasRole);
    }

    private String generateOtpCode() {
        return String.format("%06d", OTP_RANDOM.nextInt(1_000_000));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(UserUpdateRequest req) {
        log.info("Updating user: {}", req);
        UserEntity user = getUserEntity(req.getId());
        user.setFirstName(req.getFirstName());
        user.setLastName(req.getLastName());
        user.setGender(req.getGender());
        user.setBirthday(req.getBirthday());
        user.setEmail(req.getEmail());
        user.setPhone(req.getPhone());
        user.setAvatarUrl(req.getAvatarUrl());

        userRepository.save(user);
        log.info("Updated user: {}", user);
    }

    @Override
    public void changePassword(UserPasswordRequest req) {
        log.info("Changing password for user: {}", req.getId());
        UserEntity user = getUserEntity(req.getId());
        if (req.getPassword().equals(req.getConfirmPassword())) {
            user.setPassword(passwordEncoder.encode(req.getPassword()));
        } else {
            throw new InvalidDataException("Mật khẩu và mật khẩu xác nhận không khớp");
        }
        userRepository.save(user);
        log.info("Changed password for user: {}", user.getId());
    }

    @Override
    public void delelte(Long id) {
        log.info("Deleting user: {}", id);
        UserEntity user = getUserEntity(id);
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        log.info("Deleted user: {}", id);
    }

    private UserEntity getUserEntity(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));
    }

    private static UserPageResponse getUserPageResponse(int page, int size, Page<UserEntity> userEntities) {
        log.info("Convert User Entity Page: {}", page);
        List<UserResponse> userList = userEntities.stream().map(entity -> UserResponse.builder()
                .id(entity.getId())
                .firstName(entity.getFirstName())
                .lastName(entity.getLastName())
                .gender(entity.getGender())
                .birthday(entity.getBirthday())
                .username(entity.getUsername())
                .phone(entity.getPhone())
                .email(entity.getEmail())
                .avatarUrl(entity.getAvatarUrl())
                .lastSeenAt(entity.getLastSeenAt())
                .build()
        ).toList();

        UserPageResponse response = new UserPageResponse();
        response.setPageNumber(page);
        response.setPageSize(size);
        response.setTotalElements(userEntities.getTotalElements());
        response.setTotalPages(userEntities.getTotalPages());
        response.setUsers(userList);
        return response;
    }
}
