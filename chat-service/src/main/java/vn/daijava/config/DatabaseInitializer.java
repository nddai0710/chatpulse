package vn.daijava.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;
import vn.daijava.common.Gender;
import vn.daijava.common.UserStatus;
import vn.daijava.common.UserType;
import vn.daijava.model.Role;
import vn.daijava.model.UserEntity;
import vn.daijava.model.UserHasRole;
import vn.daijava.repository.RoleRepository;
import vn.daijava.repository.UserHasRoleRepository;
import vn.daijava.repository.UserRepository;

@Configuration
@RequiredArgsConstructor
@Slf4j(topic = "DATABASE-INITIALIZER")
public class DatabaseInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final UserHasRoleRepository userHasRoleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        log.info("Checking database initialization...");

        Role adminRole = roleRepository.findByName("Admin").orElseGet(() -> {
            Role role = new Role();
            role.setName("Admin");
            role.setDescription("Administrator role");
            return roleRepository.save(role);
        });

        Role userRole = roleRepository.findByName("User").orElseGet(() -> {
            Role role = new Role();
            role.setName("User");
            role.setDescription("Standard user role");
            return roleRepository.save(role);
        });

        if (userRepository.findByUsername("admin") == null) {
            UserEntity admin = new UserEntity();
            admin.setUsername("admin");
            admin.setPassword(passwordEncoder.encode("admin123"));
            admin.setFirstName("System");
            admin.setLastName("Admin");
            admin.setEmail("admin@daijava.vn");
            admin.setPhone("0900000001");
            admin.setGender(Gender.MALE);
            admin.setType(UserType.Admin);
            admin.setStatus(UserStatus.ACTIVE);
            admin.setEmailVerified(true);
            UserEntity savedAdmin = userRepository.save(admin);

            UserHasRole adminHasRole = UserHasRole.builder()
                    .user(savedAdmin)
                    .role(adminRole)
                    .build();
            userHasRoleRepository.save(adminHasRole);
            log.info("Initialized default admin user -> username: admin / password: admin123");
        }

        if (userRepository.findByUsername("john_doe") == null) {
            UserEntity john = new UserEntity();
            john.setUsername("john_doe");
            john.setPassword(passwordEncoder.encode("user123"));
            john.setFirstName("John");
            john.setLastName("Doe");
            john.setEmail("john@daijava.vn");
            john.setPhone("0900000002");
            john.setGender(Gender.MALE);
            john.setType(UserType.User);
            john.setStatus(UserStatus.ACTIVE);
            john.setEmailVerified(true);
            UserEntity savedJohn = userRepository.save(john);

            UserHasRole johnHasRole = UserHasRole.builder()
                    .user(savedJohn)
                    .role(userRole)
                    .build();
            userHasRoleRepository.save(johnHasRole);
            log.info("Initialized default user -> username: john_doe / password: user123");
        }

        if (userRepository.findByUsername("jane_doe") == null) {
            UserEntity jane = new UserEntity();
            jane.setUsername("jane_doe");
            jane.setPassword(passwordEncoder.encode("user123"));
            jane.setFirstName("Jane");
            jane.setLastName("Doe");
            jane.setEmail("jane@daijava.vn");
            jane.setPhone("0900000003");
            jane.setGender(Gender.FEMALE);
            jane.setType(UserType.User);
            jane.setStatus(UserStatus.ACTIVE);
            jane.setEmailVerified(true);
            UserEntity savedJane = userRepository.save(jane);

            UserHasRole janeHasRole = UserHasRole.builder()
                    .user(savedJane)
                    .role(userRole)
                    .build();
            userHasRoleRepository.save(janeHasRole);
            log.info("Initialized default user -> username: jane_doe / password: user123");
        }
    }
}
