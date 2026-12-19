package com.ssutime.auth

import com.ssutime.auth.domain.User
import com.ssutime.auth.domain.UserDevice
import com.ssutime.auth.infrastructure.UserDeviceRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager
import java.time.LocalDateTime

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserDeviceRepositoryTest
    @Autowired
    constructor(
        private val repository: UserDeviceRepository,
        private val entityManager: TestEntityManager,
    ) {
        @Test
        fun `send failures accumulate with the latest code and reset after success`() {
            val user = entityManager.persist(User.create("auth-key", "20****01"))
            val device = entityManager.persist(UserDevice.create(user, "token"))
            entityManager.flush()
            entityManager.clear()
            val firstFailure = LocalDateTime.of(2026, 12, 19, 10, 0)
            val secondFailure = firstFailure.plusMinutes(15)

            assertEquals(1, repository.recordSendFailure(device.id, "UNAVAILABLE", firstFailure))
            assertEquals(1, repository.recordSendFailure(device.id, "INTERNAL", secondFailure))
            entityManager.clear()

            val failing = repository.findById(device.id).get()
            assertEquals(2, failing.consecutiveFailureCount)
            assertEquals(secondFailure, failing.lastFailedAt)
            assertEquals("INTERNAL", failing.lastFailureCode)

            assertEquals(1, repository.resetSendFailures(device.id))
            entityManager.clear()

            val recovered = repository.findById(device.id).get()
            assertEquals(0, recovered.consecutiveFailureCount)
            // The last failure stays as history for operators.
            assertEquals(secondFailure, recovered.lastFailedAt)
            assertEquals("INTERNAL", recovered.lastFailureCode)
            // Healthy devices are left untouched.
            assertEquals(0, repository.resetSendFailures(device.id))
        }

        @Test
        fun `deleting an already removed device is a no-op`() {
            val user = entityManager.persist(User.create("auth-key", "20****01"))
            val device = entityManager.persist(UserDevice.create(user, "token"))
            entityManager.flush()
            entityManager.clear()

            assertEquals(1, repository.deleteDevice(device.id))
            assertEquals(0, repository.deleteDevice(device.id))
            assertEquals(false, repository.existsById(device.id))
        }
    }
