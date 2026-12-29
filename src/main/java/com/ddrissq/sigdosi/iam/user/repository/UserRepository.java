package com.ddrissq.sigdosi.iam.user.repository;

import com.ddrissq.sigdosi.iam.security.authorization.UserAuthority;
import com.ddrissq.sigdosi.iam.user.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    // Espera a los cambios en curso y vuelve a comprobar el correo una vez confirmados.
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<User> findSharedByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<User> findSharedById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<User> findLockedById(UUID id);

    @Query("""
            select new com.ddrissq.sigdosi.iam.security.authorization.UserAuthority(
                u.status, p.module, p.action)
            from User u
            join u.role r
            left join r.permissions p
            where u.id = :id
            """)
    List<UserAuthority> findAuthoritiesById(UUID id);

    @Query(value = "select cast(pg_advisory_xact_lock(7411001) as text)", nativeQuery = true)
    String lockAdministration();

    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    boolean existsByProfileCui(String cui);
    boolean existsByProfileCuiAndIdNot(String cui, UUID id);

    boolean existsByProfilePhoneNumber(String phoneNumber);
    boolean existsByProfilePhoneNumberAndIdNot(String phoneNumber, UUID id);

}
