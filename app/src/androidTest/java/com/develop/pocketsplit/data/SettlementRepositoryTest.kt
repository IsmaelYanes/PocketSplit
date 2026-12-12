package com.develop.pocketsplit.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.develop.pocketsplit.data.local.PocketSplitDatabase
import com.develop.pocketsplit.data.repository.CreateGroupResult
import com.develop.pocketsplit.data.repository.GroupRepository
import com.develop.pocketsplit.data.repository.RecordSettlementResult
import com.develop.pocketsplit.data.repository.VoidSettlementResult
import com.develop.pocketsplit.model.GroupParticipant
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
class SettlementRepositoryTest {

    private lateinit var db: PocketSplitDatabase
    private lateinit var repository: GroupRepository
    private val ownerProvider = FixedOwnerProvider("test-user")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PocketSplitDatabase::class.java).build()
        repository = GroupRepository(db, ownerProvider)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun recordSettlement_acceptsLargeAmountsAndInactiveParticipants() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        db.groupParticipantDao().update(participants[0].copy(isActive = false))
        db.groupParticipantDao().update(participants[1].copy(isActive = false))

        val result = repository.recordSettlement(
            groupId,
            participants[1].id,
            participants[0].id,
            Long.MAX_VALUE
        )

        assertTrue(result is RecordSettlementResult.Recorded)
        val saved = (result as RecordSettlementResult.Recorded).settlement
        assertEquals(groupId, saved.financeId)
        assertEquals(participants[1].id, saved.fromParticipantId)
        assertEquals(participants[0].id, saved.toParticipantId)
        assertEquals(Long.MAX_VALUE, saved.amountCents)
        assertNull(saved.voidedAt)
        assertEquals(1, db.settlementDao().getByFinanceId(groupId).size)
    }

    @Test
    fun recordSettlement_rejectsInvalidParticipantsWithoutWriting() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        val (otherGroupId, otherParticipants) = createGroup("Marta", "Pablo")

        assertTrue(
            repository.recordSettlement(groupId, participants[0].id, participants[0].id, 100)
                is RecordSettlementResult.InvalidParticipants
        )
        assertTrue(
            repository.recordSettlement(groupId, participants[0].id, otherParticipants[1].id, 100)
                is RecordSettlementResult.InvalidParticipants
        )
        assertTrue(
            repository.recordSettlement(groupId, "missing", participants[1].id, 100)
                is RecordSettlementResult.InvalidParticipants
        )
        assertTrue(db.settlementDao().getByFinanceId(groupId).isEmpty())
        assertTrue(db.settlementDao().getByFinanceId(otherGroupId).isEmpty())
    }

    @Test
    fun recordSettlement_rejectsNonPositiveAmountsWithoutWriting() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")

        assertTrue(
            repository.recordSettlement(groupId, participants[0].id, participants[1].id, 0)
                is RecordSettlementResult.InvalidAmount
        )
        assertTrue(
            repository.recordSettlement(groupId, participants[0].id, participants[1].id, -1)
                is RecordSettlementResult.InvalidAmount
        )
        assertTrue(db.settlementDao().getByFinanceId(groupId).isEmpty())
    }

    @Test
    fun recordSettlement_rollsBackWhenStorageFails() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fail_settlement BEFORE INSERT ON settlements " +
                "BEGIN SELECT RAISE(ABORT, 'forced failure'); END"
        )

        val result = repository.recordSettlement(
            groupId,
            participants[0].id,
            participants[1].id,
            100
        )

        assertTrue(result is RecordSettlementResult.StorageError)
        assertTrue(db.settlementDao().getByFinanceId(groupId).isEmpty())
    }

    @Test
    fun voidSettlement_preservesRecordAndIsIdempotent() = runBlocking {
        val (groupId, participants) = createGroup("Ana", "Luis")
        val settlement = (repository.recordSettlement(
            groupId,
            participants[1].id,
            participants[0].id,
            250
        ) as RecordSettlementResult.Recorded).settlement

        assertTrue(
            repository.voidSettlement(settlement.id) is VoidSettlementResult.Voided
        )
        val voided = db.settlementDao().getById(settlement.id)
        assertNotNull(voided)
        assertEquals(250L, voided?.amountCents)
        assertEquals(participants[1].id, voided?.fromParticipantId)
        assertNotNull(voided?.voidedAt)
        val voidedAt = voided?.voidedAt

        assertTrue(
            repository.voidSettlement(settlement.id) is VoidSettlementResult.Voided
        )
        assertEquals(voidedAt, db.settlementDao().getById(settlement.id)?.voidedAt)
        assertEquals(1, db.settlementDao().getByFinanceId(groupId).size)
    }

    @Test
    fun voidSettlement_returnsNotFoundForUnknownId() = runBlocking {
        assertTrue(repository.voidSettlement("missing") is VoidSettlementResult.NotFound)
    }

    private suspend fun createGroup(vararg names: String): Pair<String, List<GroupParticipant>> {
        val result = repository.createGroup("Grupo", names.toList())
        assertTrue(result is CreateGroupResult.Created)
        val groupId = (result as CreateGroupResult.Created).finance.id
        return groupId to repository.observeParticipants(groupId).first()
    }
}
