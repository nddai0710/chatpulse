package vn.daijava.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import vn.daijava.model.UserHasRole;

import java.util.List;

@Repository
public interface UserHasRoleRepository extends JpaRepository<UserHasRole, Integer> {

    List<UserHasRole> findByUserId(Long userId);
}
