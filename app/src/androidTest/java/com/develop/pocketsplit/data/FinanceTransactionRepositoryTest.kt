package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.FinanceRepository
import com.develop.pocketsplit.data.repository.FinanceTransactionRepository
import com.develop.pocketsplit.data.sync.SyncTrigger
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.SyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class FinanceTransactionRepositoryTest {

    private lateinit var db: PocketSplitDatabase
    private lateinit var financeRepository: FinanceRepository
    private lateinit var transactionRepository: FinanceTransactionRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        financeRepository = FinanceRepository(db, FixedOwnerProvider())
        transactionRepository = FinanceTransactionRepository(db, FixedOwnerProvider())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun add_persistsTransactionsOnlyForTheirFinanceInCreationOrder() = runBlocking {
        financeRepository.createPersonalFinance("Viaje")
        financeRepository.createPersonalFinance("Ahorro")
        val finances = financeRepository.observeFinances().first()
        val travel = finances.first { it.name == "Viaje" }
        val savings = finances.first { it.name == "Ahorro" }

        transactionRepository.add(travel.id, 1_500, CategoryType.INCOME, "Abono")
        transactionRepository.add(travel.id, 250, CategoryType.EXPENSE, "Comida")
        transactionRepository.add(savings.id, 300, CategoryType.EXPENSE, "Transporte")

        val travelTransactions = transactionRepository.observeTransactions(travel.id).first()
        assertEquals(listOf("Abono", "Comida"), travelTransactions.map { it.description })
        assertEquals(listOf(1_500L, 250L), travelTransactions.map { it.amountCents })
        assertEquals(listOf(CategoryType.INCOME, CategoryType.EXPENSE), travelTransactions.map { it.type })
        assertEquals(
            listOf("Transporte"),
            transactionRepository.observeTransactions(savings.id).first().map { it.description }
        )
    }

    @Test
    fun add_rejectsMissingFinanceNonPositiveAmountAndBlankDescription() = runBlocking {
        financeRepository.createPersonalFinance("Viaje")
        val financeId = financeRepository.observeFinances().first().single().id

        assertRejected { transactionRepository.add("missing", 100, CategoryType.INCOME, "Ingreso") }
        assertRejected { transactionRepository.add(financeId, 0, CategoryType.INCOME, "Ingreso") }
        assertRejected { transactionRepository.add(financeId, -1, CategoryType.EXPENSE, "Gasto") }
        assertRejected { transactionRepository.add(financeId, 100, CategoryType.EXPENSE, "   ") }

        assertTrue(transactionRepository.observeTransactions(financeId).first().isEmpty())
    }

    @Test
    fun observeBalanceCents_includesOpeningBalanceAndKeepsFinancesIsolated() = runBlocking {
        financeRepository.createPersonalFinance("Viaje", openingBalanceCents = 10_000)
        financeRepository.createPersonalFinance("Ahorro", openingBalanceCents = 5_000)
        val finances = financeRepository.observeFinances().first()
        val travel = finances.first { it.name == "Viaje" }
        val savings = finances.first { it.name == "Ahorro" }

        transactionRepository.add(travel.id, 500, CategoryType.INCOME, "Reembolso")
        transactionRepository.add(travel.id, 375, CategoryType.EXPENSE, "Comida")
        transactionRepository.add(savings.id, 600, CategoryType.EXPENSE, "Transporte")

        assertEquals(10_125L, financeRepository.observeBalanceCents(travel.id).first())
        assertEquals(4_400L, financeRepository.observeBalanceCents(savings.id).first())
    }

    @Test
    fun observeBalanceCents_failsExplicitlyOnOverflow() = runBlocking {
        financeRepository.createPersonalFinance("Ahorro", openingBalanceCents = Long.MAX_VALUE)
        val financeId = financeRepository.observeFinances().first().single().id
        transactionRepository.add(financeId, 1, CategoryType.INCOME, "Ingreso")

        val overflowDetected = try {
            financeRepository.observeBalanceCents(financeId).first()
            false
        } catch (_: ArithmeticException) {
            true
        }
        assertTrue(overflowDetected)
    }

    @Test
    fun deletingFinanceCascadesOnlyItsTransactions() = runBlocking {
        financeRepository.createPersonalFinance("Viaje")
        financeRepository.createPersonalFinance("Ahorro")
        val finances = financeRepository.observeFinances().first()
        val travel = finances.first { it.name == "Viaje" }
        val savings = finances.first { it.name == "Ahorro" }
        transactionRepository.add(travel.id, 500, CategoryType.INCOME, "Reembolso")
        transactionRepository.add(savings.id, 600, CategoryType.EXPENSE, "Transporte")

        financeRepository.deleteFinance(travel.id)

        assertTrue(transactionRepository.observeTransactions(travel.id).first().isEmpty())
        assertEquals(
            listOf("Transporte"),
            transactionRepository.observeTransactions(savings.id).first().map { it.description }
        )
    }

    @Test
    fun transactionsAndBalanceSurviveDatabaseReopening() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "finance-transactions-${UUID.randomUUID()}.db"
        context.deleteDatabase(databaseName)
        var diskDatabase = openDatabase(context, databaseName)

        try {
            var financeRepo = FinanceRepository(diskDatabase, FixedOwnerProvider())
            var transactionRepo = FinanceTransactionRepository(diskDatabase, FixedOwnerProvider())
            financeRepo.createPersonalFinance("Viaje", openingBalanceCents = 2_000)
            val finance = financeRepo.observeFinances().first().single()
            transactionRepo.add(finance.id, 500, CategoryType.INCOME, "Reembolso")
            transactionRepo.add(finance.id, 125, CategoryType.EXPENSE, "Comida")

            diskDatabase.close()
            diskDatabase = openDatabase(context, databaseName)
            financeRepo = FinanceRepository(diskDatabase, FixedOwnerProvider())
            transactionRepo = FinanceTransactionRepository(diskDatabase, FixedOwnerProvider())

            assertEquals(
                listOf("Reembolso", "Comida"),
                transactionRepo.observeTransactions(finance.id).first().map { it.description }
            )
            assertEquals(2_375L, financeRepo.observeBalanceCents(finance.id).first())
        } finally {
            diskDatabase.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun add_withAccount_storesOwnerAsPendingAndRequestsSync() = runBlocking {
        var syncRequests = 0
        val trigger = SyncTrigger { syncRequests += 1 }
        val accountFinances = FinanceRepository(db, FixedOwnerProvider(ACCOUNT_OWNER), trigger)
        val accountTransactions =
            FinanceTransactionRepository(db, FixedOwnerProvider(ACCOUNT_OWNER), trigger)
        accountFinances.createPersonalFinance("Viaje")
        val financeId = accountFinances.observeFinances().first().single().id
        syncRequests = 0

        accountTransactions.add(financeId, 750, CategoryType.EXPENSE, "Cena")

        val stored = db.financeTransactionDao().getByFinanceId(financeId).single()
        assertEquals(ACCOUNT_OWNER, stored.ownerId)
        assertEquals(SyncState.PENDING, stored.syncState)
        assertEquals(1, syncRequests)
    }

    @Test
    fun add_withoutAccount_storesEmptyOwnerAsPending() = runBlocking {
        financeRepository.createPersonalFinance("Local")
        val financeId = financeRepository.observeFinances().first().single().id

        transactionRepository.add(financeId, 100, CategoryType.INCOME, "Ingreso")

        val stored = db.financeTransactionDao().getByFinanceId(financeId).single()
        assertEquals("", stored.ownerId)
        assertEquals(SyncState.PENDING, stored.syncState)
    }

    @Test
    fun add_rejectedInput_doesNotRequestSync() = runBlocking {
        var syncRequests = 0
        val trigger = SyncTrigger { syncRequests += 1 }
        val accountTransactions =
            FinanceTransactionRepository(db, FixedOwnerProvider(ACCOUNT_OWNER), trigger)

        assertRejected { accountTransactions.add("missing", 100, CategoryType.INCOME, "Ingreso") }

        assertEquals(0, syncRequests)
    }

    @Test
    fun add_isRejectedForAFinanceMarkedAsDeleted() = runBlocking {
        val accountFinances = FinanceRepository(db, FixedOwnerProvider(ACCOUNT_OWNER))
        val accountTransactions =
            FinanceTransactionRepository(db, FixedOwnerProvider(ACCOUNT_OWNER))
        accountFinances.createPersonalFinance("Viaje")
        val financeId = accountFinances.observeFinances().first().single().id
        accountFinances.deleteFinance(financeId) // borrado lógico: la fila sigue en Room

        assertRejected { accountTransactions.add(financeId, 100, CategoryType.EXPENSE, "Gasto") }

        assertTrue(db.financeTransactionDao().getByFinanceId(financeId).isEmpty())
    }

    private suspend fun assertRejected(block: suspend () -> Unit) {
        try {
            block()
            fail("Se esperaba rechazar la operación")
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun openDatabase(context: Context, databaseName: String): PocketSplitDatabase =
        Room.databaseBuilder(context, PocketSplitDatabase::class.java, databaseName)
            .addMigrations(
                PocketSplitDatabase.MIGRATION_1_2,
                PocketSplitDatabase.MIGRATION_2_3
            )
            .build()

    private companion object {
        const val ACCOUNT_OWNER = "uid-1"
    }
}