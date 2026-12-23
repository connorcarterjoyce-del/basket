package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes ORDER BY isFavourite DESC, createdAt DESC")
    fun observeAll(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecipeEntity?

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(recipes: List<RecipeEntity>)

    @Query("UPDATE recipes SET isFavourite = :fav WHERE id = :id")
    suspend fun setFavourite(id: String, fav: Boolean)

    @Query("UPDATE recipes SET userRating = :rating WHERE id = :id")
    suspend fun setRating(id: String, rating: Int)

    @Query("UPDATE recipes SET swipeState = :state WHERE id = :id")
    suspend fun setSwipeState(id: String, state: String)

    @Delete
    suspend fun delete(recipe: RecipeEntity)
}

@Dao
interface KitchenDao {
    @Query("SELECT * FROM kitchen_items ORDER BY CASE WHEN expiryDateMs IS NULL THEN 1 ELSE 0 END, expiryDateMs ASC, name ASC")
    fun observeAll(): Flow<List<KitchenItemEntity>>

    @Query("SELECT * FROM kitchen_items")
    suspend fun getAllOnce(): List<KitchenItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: KitchenItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<KitchenItemEntity>)

    @Update
    suspend fun update(item: KitchenItemEntity)

    @Delete
    suspend fun delete(item: KitchenItemEntity)

    @Query("DELETE FROM kitchen_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM kitchen_items")
    suspend fun clearAll()
}

@Dao
interface MealPlanDao {
    @Query("SELECT * FROM meal_plan_entries WHERE weekStartIso = :weekIso ORDER BY dayIndex ASC, mealSlot ASC")
    fun observeWeek(weekIso: String): Flow<List<MealPlanEntryEntity>>

    @Query("SELECT * FROM meal_plan_entries WHERE weekStartIso = :weekIso")
    suspend fun getWeekOnce(weekIso: String): List<MealPlanEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MealPlanEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<MealPlanEntryEntity>)

    @Update
    suspend fun update(entry: MealPlanEntryEntity)

    @Delete
    suspend fun delete(entry: MealPlanEntryEntity)

    @Query("DELETE FROM meal_plan_entries WHERE weekStartIso = :weekIso AND isLocked = 0")
    suspend fun deleteUnlockedForWeek(weekIso: String)

    @Query("DELETE FROM meal_plan_entries")
    suspend fun clearAll()
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_items ORDER BY isChecked ASC, department ASC, name ASC")
    fun observeAll(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT * FROM shopping_items")
    suspend fun getAllOnce(): List<ShoppingItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShoppingItemEntity>)

    @Update
    suspend fun update(item: ShoppingItemEntity)

    @Delete
    suspend fun delete(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE isCustom = 0")
    suspend fun clearGeneratedItems()

    @Query("DELETE FROM shopping_items")
    suspend fun clearAll()
}

@Dao
interface HouseholdDao {
    @Query("SELECT * FROM household_profiles ORDER BY id ASC")
    fun observeAll(): Flow<List<HouseholdProfileEntity>>

    @Query("SELECT * FROM household_profiles")
    suspend fun getAllOnce(): List<HouseholdProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: HouseholdProfileEntity): Long

    @Update
    suspend fun update(profile: HouseholdProfileEntity)

    @Delete
    suspend fun delete(profile: HouseholdProfileEntity)

    @Query("DELETE FROM household_profiles")
    suspend fun clearAll()
}

@Dao
interface SpendDao {
    @Query("SELECT * FROM spend_records ORDER BY dateMs DESC")
    fun observeAll(): Flow<List<SpendRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SpendRecordEntity): Long

    @Delete
    suspend fun delete(record: SpendRecordEntity)

    @Query("DELETE FROM spend_records")
    suspend fun clearAll()
}

@Dao
interface WasteLogDao {
    @Query("SELECT * FROM waste_logs ORDER BY dateMs DESC")
    fun observeAll(): Flow<List<WasteLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: WasteLogEntity): Long

    @Query("DELETE FROM waste_logs")
    suspend fun clearAll()
}

@Dao
interface SavedPlanDao {
    @Query("SELECT * FROM saved_meal_plans ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<SavedMealPlanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: SavedMealPlanEntity): Long

    @Delete
    suspend fun delete(plan: SavedMealPlanEntity)

    @Query("DELETE FROM saved_meal_plans")
    suspend fun clearAll()
}

@Dao
interface ChefMessageDao {
    @Query("SELECT * FROM chef_messages ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<ChefMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: ChefMessageEntity): Long

    @Query("DELETE FROM chef_messages")
    suspend fun clearAll()
}
