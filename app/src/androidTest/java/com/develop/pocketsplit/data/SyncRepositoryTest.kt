package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.remote.RemoteSnapshot
import com.develop.pocketsplit.data.repository.SyncRepository
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.Finance
import com.develop.pocketsplit.model.FinanceTransaction
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SyncRepositoryTest {

    private lateinit var db: PocketSplitDatabase
    private lateinit var sync: SyncRepository
    private val owner = "uid-1"

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        sync = SyncRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun remoteFinance(id: String, name: String, updatedAt: Long) = Finance(
        id = id,
        name = name,
        ownerId = owner,
        updatedAt = updatedAt,
        syncState = SyncState.SYNCED
    )

    private fun remoteTransaction(id: String, financeId: String, description: String) =
        FinanceTransaction(
            id = id,
            financeId = financeId,
            amountCents = 100,
            type = CategoryType.EXPENSE,
            description = description,
            ownerId = owner,
            syncState = SyncState.SYNCED
        )

    private fun financesSnapshot(items: List<Finance>, authoritative: Boolean = true) =
        RemoteSnapshot(items, authoritative)

    private fun transactionsSnapshot(items: List<FinanceTransaction>) =
        RemoteSnapshot(items, true)

    private val noTransactions = RemoteSnapshot<FinanceTransaction>(emptyList(), true)

    @Test
    fun remoteFinance_isStoredAsSynced() = runBlocking {
        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Viaje", 10))),
            noTransactions
        )

        assertEquals(SyncState.SYNCED, db.financeDao().getById("f1")?.syncState)
        assertEquals(owner, db.financeDao().getById("f1")?.ownerId)
    }

    @Test
    fun pendingLocalFinance_isNotOverwrittenByRemote() = runBlocking {
        db.financeDao().insert(Finance(id = "f1", name = "Local", ownerId = owner, updatedAt = 20))

        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Remoto", 30))),
            noTransactions
        )

        assertEquals("Local", db.financeDao().getById("f1")?.name)
        assertEquals(SyncState.PENDING, db.financeDao().getById("f1")?.syncState)
    }

    @Test
    fun newerRemoteFinance_updatesSyncedLocal() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Antiguo", ownerId = owner, updatedAt = 10, syncState = SyncState.SYNCED)
        )

        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Renombrado en otro móvil", 60))),
            noTransactions
        )

        assertEquals("Renombrado en otro móvil", db.financeDao().getById("f1")?.name)
    }

    @Test
    fun olderRemoteFinance_isIgnoredBySyncedLocal() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Nuevo", ownerId = owner, updatedAt = 50, syncState = SyncState.SYNCED)
        )

        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Viejo", 10))),
            noTransactions
        )

        assertEquals("Nuevo", db.financeDao().getById("f1")?.name)
    }

    @Test
    fun softDeletedPendingFinance_isNotResurrectedByRemote() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Borrada", ownerId = owner, updatedAt = 20, deleted = true)
        )

        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Borrada", 90))),
            noTransactions
        )

        assertNull(db.financeDao().getById("f1"))
        assertTrue(db.financeDao().getAllByOwner(owner).single().deleted)
    }

    @Test
    fun syncedFinanceMissingInServerSnapshot_isRemoved() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Borrada en otro móvil", ownerId = owner, syncState = SyncState.SYNCED)
        )

        sync.applyRemote(owner, financesSnapshot(emptyList(), authoritative = true), noTransactions)

        assertNull(db.financeDao().getById("f1"))
    }

    @Test
    fun syncedFinanceMissingInCacheSnapshot_isKept() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Cuenta", ownerId = owner, syncState = SyncState.SYNCED)
        )

        sync.applyRemote(owner, financesSnapshot(emptyList(), authoritative = false), noTransactions)

        assertNotNull(db.financeDao().getById("f1"))
    }

    @Test
    fun pendingFinanceMissingInServerSnapshot_isKept() = runBlocking {
        // Creada sin conexión y todavía sin subir: el servidor aún no la conoce.
        db.financeDao().insert(Finance(id = "f1", name = "Nueva", ownerId = owner))

        sync.applyRemote(owner, financesSnapshot(emptyList(), authoritative = true), noTransactions)

        assertNotNull(db.financeDao().getById("f1"))
    }

    @Test
    fun financeDeletedRemotely_alsoRemovesItsLocalTransactions() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Cuenta", ownerId = owner, syncState = SyncState.SYNCED)
        )
        db.financeTransactionDao().insert(remoteTransaction("t1", "f1", "Café"))

        sync.applyRemote(owner, financesSnapshot(emptyList(), authoritative = true), noTransactions)

        assertTrue(db.financeTransactionDao().getByFinanceId("f1").isEmpty())
    }

    @Test
    fun applyRemote_neverTouchesAnotherOwnersData() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f-ajena", name = "Ajena", ownerId = "uid-2", syncState = SyncState.SYNCED)
        )

        sync.applyRemote(owner, financesSnapshot(emptyList(), authoritative = true), noTransactions)

        assertNotNull(db.financeDao().getById("f-ajena"))
    }

    @Test
    fun remoteTransaction_withLocalFinance_isStoredAsSynced() = runBlocking {
        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Viaje", 10))),
            transactionsSnapshot(listOf(remoteTransaction("t1", "f1", "Cena")))
        )

        val stored = db.financeTransactionDao().getByFinanceId("f1").single()
        assertEquals("Cena", stored.description)
        assertEquals(SyncState.SYNCED, stored.syncState)
    }

    @Test
    fun remoteTransactionWithoutLocalFinance_isDiscarded() = runBlocking {
        sync.applyRemote(
            owner,
            financesSnapshot(emptyList()),
            transactionsSnapshot(listOf(remoteTransaction("t1", "no-existe", "Huérfano")))
        )

        assertTrue(db.financeTransactionDao().getByFinanceId("no-existe").isEmpty())
    }

    @Test
    fun pendingLocalTransaction_isNotOverwrittenByRemote() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Viaje", ownerId = owner, syncState = SyncState.SYNCED)
        )
        db.financeTransactionDao().insert(
            FinanceTransaction(
                id = "t1",
                financeId = "f1",
                amountCents = 100,
                type = CategoryType.EXPENSE,
                description = "Local",
                ownerId = owner
            )
        )

        sync.applyRemote(
            owner,
            financesSnapshot(listOf(remoteFinance("f1", "Viaje", 0))),
            transactionsSnapshot(listOf(remoteTransaction("t1", "f1", "Remoto")))
        )

        val stored = db.financeTransactionDao().getByFinanceId("f1").single()
        assertEquals("Local", stored.description)
        assertEquals(SyncState.PENDING, stored.syncState)
    }

    @Test
    fun applyRemote_isIdempotent() = runBlocking {
        val finances = financesSnapshot(listOf(remoteFinance("f1", "Viaje", 10)))
        val transactions = transactionsSnapshot(listOf(remoteTransaction("t1", "f1", "Cena")))

        sync.applyRemote(owner, finances, transactions)
        sync.applyRemote(owner, finances, transactions)

        assertEquals(1, db.financeDao().getAllByOwner(owner).size)
        assertEquals(1, db.financeTransactionDao().getByFinanceId("f1").size)
    }

    @Test
    fun adoptLocalData_assignsGuestDataToTheUserAndMarksItPending() = runBlocking {
        db.financeDao().insert(
            Finance(id = "f1", name = "Invitado", syncState = SyncState.SYNCED)
        )
        db.financeTransactionDao().insert(
            FinanceTransaction(
                id = "t1",
                financeId = "f1",
                amountCents = 100,
                type = CategoryType.EXPENSE,
                description = "Café",
                syncState = SyncState.SYNCED
            )
        )
        db.financeDao().insert(Finance(id = "f-ajena", name = "Ajena", ownerId = "uid-2"))

        sync.adoptLocalData(owner)

        val adopted = db.financeDao().getAllByOwner(owner).single()
        assertEquals("f1", adopted.id)
        assertEquals(SyncState.PENDING, adopted.syncState)
        assertEquals(1, db.financeTransactionDao().getPending(owner).size)
        assertTrue(db.financeDao().getAllByOwner("").isEmpty())
        assertEquals("uid-2", db.financeDao().getById("f-ajena")?.ownerId)
    }

    @Test
    fun observePendingCount_countsPendingFinancesAndTransactions() = runBlocking {
        db.financeDao().insert(Finance(id = "f1", name = "Pendiente", ownerId = owner))
        db.financeDao().insert(
            Finance(id = "f2", name = "Sincronizada", ownerId = owner, syncState = SyncState.SYNCED)
        )
        db.financeTransactionDao().insert(
            FinanceTransaction(
                id = "t1",
                financeId = "f2",
                amountCents = 100,
                type = CategoryType.INCOME,
                description = "Pendiente",
                ownerId = owner
            )
        )

        assertEquals(2, sync.observePendingCount(owner).first())
        assertEquals(0, sync.observePendingCount("uid-2").first())
    }

    @Test
    fun deleteByOwner_removesOnlyThatOwnersDataAndItsTransactions() = runBlocking {
        db.financeDao().insert(Finance(id = "f1", name = "Mía", ownerId = owner))
        db.financeDao().insert(Finance(id = "f2", name = "De otro usuario", ownerId = "uid-2"))
        db.financeTransactionDao().insert(
            FinanceTransaction(
                id = "t1",
                financeId = "f1",
                amountCents = 100,
                type = CategoryType.EXPENSE,
                description = "Café",
                ownerId = owner
            )
        )

        db.financeDao().deleteByOwner(owner)

        assertNull(db.financeDao().getById("f1"))
        assertNotNull(db.financeDao().getById("f2"))
        assertEquals(0, db.financeTransactionDao().getByFinanceId("f1").size)
    }
}