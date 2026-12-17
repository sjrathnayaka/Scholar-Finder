package com.scholarfinder.auth.repository;

import com.scholarfinder.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    Optional<User> findByVerificationToken(String token);

    Optional<User> findByResetPasswordToken(String token);

    java.util.List<User> findByRoleAndInstitutionStatus(com.scholarfinder.auth.entity.Role role, String institutionStatus);

    java.util.List<User> findByRole(com.scholarfinder.auth.entity.Role role);
}
