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

    @NotBlank(message = "firstName must be not blank")
    private String firstName;

    @NotBlank(message = "lastName must be not blank")
    private String lastName;

    private Gender gender;

    private Date birthday;

    @NotBlank(message = "username must be not blank")
    private String username;

    @NotBlank(message = "password must be not blank")
    private String password;

    @Email(message = "Email invalid")
    private String email;

    private String phone;

    private UserStatus status;

    private UserType type;
}
