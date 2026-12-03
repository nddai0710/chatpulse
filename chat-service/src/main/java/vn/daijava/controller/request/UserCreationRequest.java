package vn.daijava.controller.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import vn.daijava.common.Gender;
import vn.daijava.common.UserStatus;
import vn.daijava.common.UserType;

import java.io.Serializable;
import java.util.Date;

@Getter
@Setter
@ToString
public class UserCreationRequest implements Serializable {

    @NotBlank(message = "Vui lòng nhập tên")
    private String firstName;

    @NotBlank(message = "Vui lòng nhập họ")
    private String lastName;

    private Gender gender;

    private Date birthday;

    @NotBlank(message = "Vui lòng nhập tên đăng nhập")
    private String username;

    @NotBlank(message = "Vui lòng nhập mật khẩu")
    private String password;

    @NotBlank(message = "Vui lòng nhập địa chỉ email thật")
    @Email(message = "Định dạng email không hợp lệ")
    private String email;

    private String phone;

    private UserStatus status;

    private UserType type;
}
