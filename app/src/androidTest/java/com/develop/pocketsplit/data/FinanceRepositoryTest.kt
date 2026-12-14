package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FinanceRepositoryTest {

    private lateinit var db: PocketSplitDatabase

    /** Repositorio sin sesión (modo invitado, ownerId = ""). */
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        repository = FinanceRepository(db, FixedOwnerProvider())
    }

    @After
    fun tearDown() {
        db.close()
    }

    /** Repositorio con la sesión del usuario "uid-1". */
    private fun accountRepository(trigger: SyncTrigger = SyncTrigger.None) =
        FinanceRepository(db, FixedOwnerProvider(ACCOUNT_OWNER), trigger)

    @Test
    fun observeFinances_initiallyEmpty() = runBlocking {
        assertTrue(repository.observeFinances().first().isEmpty())
    }

    @Test
    fun addFinance_appearsInList() = runBlocking {
        repository.addFinance("Viaje a Tenerife", isGroup = true)

        val finances = repository.observeFinances().first()

        assertEquals(1, finances.size)
        assertEquals("Viaje a Tenerife", finances[0].name)
        assertTrue(finances[0].isGroup)
    }

    @Test
    fun addFinance_trimsName() = runBlocking {
        repository.addFinance("  Piso compartido  ", isGroup = false)

        assertEquals("Piso compartido", repository.observeFinances().first()[0].name)
    }

    @Test
    fun observeFinance_byId_returnsThatFinance() = runBlocking {
        repository.addFinance("Gastos personales", isGroup = false)
        val id = repository.observeFinances().first()[0].id

        assertEquals("Gastos personales", repository.observeFinance(id).first()?.name)
    }

    @Test
    fun observeFinance_unknownId_emitsNull() = runBlocking {
        assertNull(repository.observeFinance("no-existe").first())
    }

    @Test
    fun renameFinance_updatesNameAndKeepsId() = runBlocking {
        repository.addFinance("Piso", isGroup = true)
        val original = repository.observeFinances().first()[0]

        repository.renameFinance(original, "Piso compartido")

        val updated = repository.observeFinance(original.id).first()
        assertEquals("Piso compartido", updated?.name)
        assertEquals(original.id, updated?.id)
    }

    @Test
    fun deleteFinance_removesItFromList() = runBlocking {
        repository.addFinance("A borrar", isGroup = false)
        val id = repository.observeFinances().first()[0].id

        repository.deleteFinance(id)

        assertTrue(repository.observeFinances().first().isEmpty())
        assertNull(repository.observeFinance(id).first())
    }

    @Test
    fun observeFinances_ordersByCreationDate() = runBlocking {
        // Se insertan al revés para comprobar que el orden lo da el ORDER BY
        db.financeDao().insert(Finance(name = "Segunda", isGroup = false, createdAt = 2_000L))
        db.financeDao().insert(Finance(name = "Primera", isGroup = false, createdAt = 1_000L))

        val names = repository.observeFinances().first().map { it.name }

        assertEquals(listOf("Primera", "Segunda"), names)
    }

    @Test
    fun addFinance_storesPersonalAndGroupTypes() = runBlocking {
        repository.addFinance("Personal", isGroup = false)
        repository.addFinance("Grupo", isGroup = true)

        val finances = repository.observeFinances().first()

        assertEquals(false, finances.first { it.name == "Personal" }.isGroup)
        assertEquals(true, finances.first { it.name == "Grupo" }.isGroup)
    }

    @Test
    fun createPersonalFinance_trimsNameAndStoresOpeningBalanceAsPersonal() = runBlocking {
        repository.createPersonalFinance("  Ahorro  ", openingBalanceCents = 1_234)

        val finance = repository.observeFinances().first().single()
        assertEquals("Ahorro", finance.name)
        assertEquals(1234L, finance.openingBalanceCents)
        assertEquals(false, finance.isGroup)
    }

    @Test
    fun createPersonalFinance_defaultsOpeningBalanceToZero() = runBlocking {
        repository.createPersonalFinance("Cuenta")

        assertEquals(0L, repository.observeFinances().first().single().openingBalanceCents)
    }

    @Test
    fun createPersonalFinance_acceptsMaximumLongOpeningBalance() = runBlocking {
        repository.createPersonalFinance("Cuenta", openingBalanceCents = Long.MAX_VALUE)

        assertEquals(
            Long.MAX_VALUE,
            repository.observeFinances().first().single().openingBalanceCents
        )
    }

    @Test
    fun createPersonalFinance_rejectsBlankNameWithoutInserting() = runBlocking {
        try {
            repository.createPersonalFinance("   ")
            fail("Se esperaba rechazar un nombre vacío")
        } catch (_: IllegalArgumentException) {
            assertTrue(repository.observeFinances().first().isEmpty())
        }
    }

    @Test
    fun createPersonalFinance_rejectsNegativeOpeningBalanceWithoutInserting() = runBlocking {
        try {
            repository.createPersonalFinance("Cuenta", openingBalanceCents = -1)
            fail("Se esperaba rechazar un saldo negativo")
        } catch (_: IllegalArgumentException) {
            assertTrue(repository.observeFinances().first().isEmpty())
        }
    }

    @Test
    fun renameFinance_keepsGroupFlag() = runBlocking {
        repository.addFinance("Piso", isGroup = true)
        val original = repository.observeFinances().first()[0]

        repository.renameFinance(original, "Piso compartido")

        assertTrue(repository.observeFinance(original.id).first()!!.isGroup)
    }

    @Test
    fun renameFinance_keepsPersonalFlag() = runBlocking {
        repository.addFinance("Gastos", isGroup = false)
        val original = repository.observeFinances().first()[0]

        repository.renameFinance(original, "Gastos personales")

        assertEquals(false, repository.observeFinance(original.id).first()!!.isGroup)
    }

    @Test
    fun deleteFinance_onlyRemovesTheTarget() = runBlocking {
        repository.addFinance("Personal", isGroup = false)
        repository.addFinance("Grupo", isGroup = true)
        val target = repository.observeFinances().first().first { it.name == "Grupo" }

        repository.deleteFinance(target.id)

        val remaining = repository.observeFinances().first()
        assertEquals(listOf("Personal"), remaining.map { it.name })
    }

    @Test
    fun addFinance_withoutAccount_isStoredWithEmptyOwnerAndPending() = runBlocking {
        repository.addFinance("Local", isGroup = false)

        val stored = db.financeDao().getAllByOwner("").single()
        assertEquals("", stored.ownerId)
        assertEquals(SyncState.PENDING, stored.syncState)
        assertEquals(false, stored.deleted)
    }

    @Test
    fun addFinance_withAccount_storesOwnerAsPendingAndRequestsSync() = runBlocking {
        var syncRequests = 0
        val repo = accountRepository { syncRequests += 1 }

        repo.addFinance("Viaje", isGroup = true)

        val stored = db.financeDao().getAllByOwner(ACCOUNT_OWNER).single()
        assertEquals(ACCOUNT_OWNER, stored.ownerId)
        assertEquals(SyncState.PENDING, stored.syncState)
        assertEquals(1, syncRequests)
    }

    @Test
    fun createPersonalFinance_withAccount_requestsSync() = runBlocking {
        var syncRequests = 0
        val repo = accountRepository { syncRequests += 1 }

        repo.createPersonalFinance("Ahorro", openingBalanceCents = 500)

        assertEquals(1, syncRequests)
        assertEquals(ACCOUNT_OWNER, db.financeDao().getAllByOwner(ACCOUNT_OWNER).single().ownerId)
    }

    @Test
    fun createPersonalFinance_rejectedInput_doesNotRequestSync() = runBlocking {
        var syncRequests = 0
        val repo = accountRepository { syncRequests += 1 }

        try {
            repo.createPersonalFinance("   ")
            fail("Se esperaba rechazar un nombre vacío")
        } catch (_: IllegalArgumentException) {
            assertEquals(0, syncRequests)
        }
    }

    @Test
    fun renameFinance_marksItPendingWithNewerTimestampAndRequestsSync() = runBlocking {
        var syncRequests = 0
        val repo = accountRepository { syncRequests += 1 }
        db.financeDao().insert(
            Finance(
                id = "f1",
                name = "Piso",
                ownerId = ACCOUNT_OWNER,
                updatedAt = 1_000L,
                syncState = SyncState.SYNCED
            )
        )
        val original = db.financeDao().getById("f1")!!

        repo.renameFinance(original, "Piso compartido")

        val renamed = db.financeDao().getById("f1")!!
        assertEquals("Piso compartido", renamed.name)
        assertEquals(SyncState.PENDING, renamed.syncState)
        assertTrue(renamed.updatedAt > 1_000L)
        assertEquals(1, syncRequests)
    }

    @Test
    fun deleteFinance_withAccount_marksItDeletedAndKeepsTheRowUntilSynced() = runBlocking {
        var syncRequests = 0
        val repo = accountRepository { syncRequests += 1 }
        repo.addFinance("Piso", isGroup = false)
        val id = repo.observeFinances().first().single().id
        syncRequests = 0

        repo.deleteFinance(id)

        assertTrue(repo.observeFinances().first().isEmpty())
        assertNull(repo.observeFinance(id).first())
        val row = db.financeDao().getAllByOwner(ACCOUNT_OWNER).single()
        assertTrue(row.deleted)
        assertEquals(SyncState.PENDING, row.syncState)
        assertEquals(1, syncRequests)
    }

    @Test
    fun deleteFinance_withoutAccount_removesTheRowImmediately() = runBlocking {
        var syncRequests = 0
        val guestRepository = FinanceRepository(
            db,
            FixedOwnerProvider(),
            SyncTrigger { syncRequests += 1 }
        )
        guestRepository.addFinance("Local", isGroup = false)
        val id = guestRepository.observeFinances().first().single().id
        syncRequests = 0

        guestRepository.deleteFinance(id)

        assertTrue(db.financeDao().getAllByOwner("").isEmpty())
        assertEquals(0, syncRequests)
    }

    @Test
    fun observeFinances_onlyShowsTheCurrentOwnersFinances() = runBlocking {
        db.financeDao().insert(Finance(name = "Mía", ownerId = ACCOUNT_OWNER))
        db.financeDao().insert(Finance(name = "Ajena", ownerId = "uid-2"))
        db.financeDao().insert(Finance(name = "Invitado"))

        assertEquals(
            listOf("Mía"),
            accountRepository().observeFinances().first().map { it.name }
        )
        assertEquals(
            listOf("Invitado"),
            repository.observeFinances().first().map { it.name }
        )
    }

    @Test
    fun observeFinance_ofAnotherOwner_emitsNull() = runBlocking {
        db.financeDao().insert(Finance(id = "f-ajena", name = "Ajena", ownerId = "uid-2"))

        assertNull(accountRepository().observeFinance("f-ajena").first())
    }

    private companion object {
        const val ACCOUNT_OWNER = "uid-1"
    }
}