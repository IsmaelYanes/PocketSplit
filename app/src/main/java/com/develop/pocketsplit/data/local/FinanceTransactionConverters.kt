package com.develop.pocketsplit.data.local

import androidx.room.TypeConverter
import com.develop.pocketsplit.model.CategoryType

class FinanceTransactionConverters {
    @TypeConverter
    fun categoryTypeToString(type: CategoryType): String = type.name

    @TypeConverter
    fun stringToCategoryType(value: String): CategoryType = CategoryType.valueOf(value)
}
