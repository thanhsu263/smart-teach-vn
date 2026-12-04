package com.smartteach.user.repository;

import com.smartteach.user.entity.User;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByGoogleSub(String googleSub);

    /** Admin search by part of the email or name; blank query lists everyone, newest first. */
    @Query("""
            select u from User u
            where :q = '' or lower(u.email) like concat('%', :q, '%') or lower(u.fullName) like concat('%', :q, '%')
            order by u.id desc""")
    Page<User> search(@Param("q") String q, Pageable pageable);

    /**
     * Adds days to the plan in one statement, starting from now or from the current end if that is
     * later. Two payments confirmed at the same moment each add their days; neither overwrites the other.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            update users set pro_until = greatest(pro_until, :now) + make_interval(days => :days)
            where id = :id""", nativeQuery = true)
    int extendPro(@Param("id") Long id, @Param("days") int days, @Param("now") Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "update users set pro_until = null where id = :id", nativeQuery = true)
    int clearPro(@Param("id") Long id);
}
