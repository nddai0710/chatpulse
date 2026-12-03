package vn.daijava.service;

import vn.daijava.controller.request.ResendVerificationRequest;
import vn.daijava.controller.request.UserCreationRequest;
import vn.daijava.controller.request.UserPasswordRequest;
import vn.daijava.controller.request.UserUpdateRequest;
import vn.daijava.controller.request.VerifyEmailRequest;
import vn.daijava.controller.response.UserPageResponse;
import vn.daijava.controller.response.UserResponse;

import java.util.Map;

public interface UserService {

    UserPageResponse findAll(String keyword, String sort, int page, int size);

    UserPageResponse searchActiveUsers(String keyword, int page, int size);

    UserResponse findById(Long id);

    UserResponse findByUsername(String username);

    UserResponse findByEmail(String email);

    long save(UserCreationRequest req);

    Map<String, Object> registerWithEmailVerification(UserCreationRequest req);

    void verifyEmail(VerifyEmailRequest req);

    void resendVerificationCode(ResendVerificationRequest req);

    void update(UserUpdateRequest req);

    void changePassword(UserPasswordRequest req);

    void delelte(Long id);
}
