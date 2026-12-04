package com.smartteach.billing.repository;

import com.smartteach.billing.entity.ProOrder;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProOrderRepository extends JpaRepository<ProOrder, Long> {

    /**
     * SELECT ... FOR UPDATE: a double click on "Pay" (or a gateway retrying its webhook) waits here
     * until the first request commits, then sees the order already paid and adds no second period.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ProOrder o where o.code = :code")
    Optional<ProOrder> findByCodeForUpdate(@Param("code") String code);

    Optional<ProOrder> findByCode(String code);

    List<ProOrder> findByUserIdOrderByIdDesc(Long userId, Limit limit);
}
