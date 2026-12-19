package com.ssutime.auth.infrastructure

import com.ssutime.auth.domain.User
import com.ssutime.auth.domain.UserDevice
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

interface UserDeviceRepository : JpaRepository<UserDevice, Long> {
    fun findByUserAndFcmToken(
        user: User,
        fcmToken: String,
    ): UserDevice?

    fun findAllByUser(user: User): List<UserDevice>

    @Modifying
    @Transactional
    @Query(
        """
        UPDATE UserDevice d
        SET d.consecutiveFailureCount = d.consecutiveFailureCount + 1,
            d.lastFailedAt = :failedAt,
            d.lastFailureCode = :failureCode
        WHERE d.id = :id
        """,
    )
    fun recordSendFailure(
        id: Long,
        failureCode: String,
        failedAt: LocalDateTime,
    ): Int

    @Modifying
    @Transactional
    @Query("UPDATE UserDevice d SET d.consecutiveFailureCount = 0 WHERE d.id = :id AND d.consecutiveFailureCount > 0")
    fun resetSendFailures(id: Long): Int

    // A bulk delete stays a no-op when a concurrent run has already removed the device.
    @Modifying
    @Transactional
    @Query("DELETE FROM UserDevice d WHERE d.id = :id")
    fun deleteDevice(id: Long): Int
}
