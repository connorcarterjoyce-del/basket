package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RecipeEntity::class,
        KitchenItemEntity::class,
        MealPlanEntryEntity::class,
        ShoppingItemEntity::class,
        HouseholdProfileEntity::class,
        SpendRecordEntity::class,
        WasteLogEntity::class,
        SavedMealPlanEntity::class,
        ChefMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BasketDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
    abstract fun kitchenDao(): KitchenDao
    abstract fun mealPlanDao(): MealPlanDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun householdDao(): HouseholdDao
    abstract fun spendDao(): SpendDao
    abstract fun wasteLogDao(): WasteLogDao
    abstract fun savedPlanDao(): SavedPlanDao
    abstract fun chefMessageDao(): ChefMessageDao

    companion object {
        @Volatile
        private var INSTANCE: BasketDatabase? = null

        fun getInstance(context: Context): BasketDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BasketDatabase::class.java,
                    "basket_database.db"
                ).build().also { INSTANCE = it }
            }
    }
}
