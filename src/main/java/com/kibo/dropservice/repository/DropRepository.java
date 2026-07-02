package com.kibo.dropservice.repository;

import com.kibo.dropservice.entity.Drop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface DropRepository extends JpaRepository<Drop, Long> {

    /**
     * Atomically decrements available_units only if enough units remain.
     * This single conditional UPDATE is what actually prevents overselling -
     * MySQL evaluates the WHERE clause and applies the row change atomically,
     * so two concurrent requests racing for the last unit cannot both succeed.
     * Returns the number of rows updated: 1 = success, 0 = not enough stock.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Drop d SET d.availableUnits = d.availableUnits - :qty " +
           "WHERE d.id = :dropId AND d.availableUnits >= :qty")
    int decrementAvailableUnits(@Param("dropId") Long dropId, @Param("qty") int qty);

    /**
     * Atomically returns units to the pool (cancel / expire). Bounded by
     * totalUnits as a defensive guard against double-release bugs.
     */
    @Modifying
    @Transactional
    @Query("UPDATE Drop d SET d.availableUnits = d.availableUnits + :qty " +
           "WHERE d.id = :dropId AND d.availableUnits + :qty <= d.totalUnits")
    int incrementAvailableUnits(@Param("dropId") Long dropId, @Param("qty") int qty);
}
