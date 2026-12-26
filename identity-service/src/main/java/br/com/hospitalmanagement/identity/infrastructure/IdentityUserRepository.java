package br.com.hospitalmanagement.identity.infrastructure;

import br.com.hospitalmanagement.identity.domain.IdentityUser;

import java.util.UUID;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IdentityUserRepository extends JpaRepository<IdentityUser, UUID> {

    boolean existsByUsernameIgnoreCase(String username);

    Optional<IdentityUser> findByUsernameIgnoreCase(String username);

    Page<IdentityUser> findAllByOrderByUsernameAsc(Pageable pageable);
}
