package vn.daijava.controller.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
public class VerifyEmailRequest implements Serializable {

    @NotBlank(message = "Vui lòng nhập địa chỉ email")
    @Email(message = "Định dạng email không hợp lệ")
    private String email;

    @NotBlank(message = "Vui lòng nhập mã xác thực OTP")
    @Pattern(regexp = "^\\d{6}$", message = "Mã OTP phải gồm đúng 6 chữ số")
    private String code;
}
