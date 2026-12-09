package com.develop.pocketsplit.data.local

import androidx.room.TypeConverter
import com.develop.pocketsplit.domain.SplitMethod
import com.develop.pocketsplit.model.CategoryType
import com.develop.pocketsplit.model.SyncState

class FinanceTransactionConverters {
    @TypeConverter
    fun categoryTypeToString(type: CategoryType): String = type.name

    @TypeConverter
    fun stringToCategoryType(value: String): CategoryType = CategoryType.valueOf(value)

    @TypeConverter
    fun splitMethodToString(method: SplitMethod): String = method.name

    @TypeConverter
    fun stringToSplitMethod(value: String): SplitMethod = SplitMethod.valueOf(value)

    @TypeConverter
    fun syncStateToString(state: SyncState): String = state.name

    @TypeConverter
    fun stringToSyncState(value: String): SyncState = SyncState.valueOf(value)
}
