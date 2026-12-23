package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.RecipeEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.UUID

private const val TAG = "BasketAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class ParsedReceiptLine(
    val name: String,
    val quantity: Double,
    val unit: String,
    val priceGbp: Double,
    val department: String,
    val confidenceNote: String
)

data class ParsedReceiptResult(
    val supermarketName: String,
    val purchaseDateIso: String,
    val totalAmountGbp: Double,
    val discountAmountGbp: Double,
    val items: List<ParsedReceiptLine>
)

class BasketAiRepository {

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    // ---- Structured Recipe Generation ----
    private val recipeSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Concise appealing UK recipe name"),
            "description" to Schema.string("One or two sentence editorial summary"),
            "cuisine" to Schema.string("Cuisine e.g. British, Italian, Indian, Chinese, Thai, Mexican"),
            "category" to Schema.string("Category e.g. High Protein, Fakeaways, Air Fryer, One-Pot, Quick Meals, Budget Meals"),
            "mealSlot" to Schema.enumeration(listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK", "DESSERT")),
            "prepMinutes" to Schema.integer("Preparation minutes"),
            "cookMinutes" to Schema.integer("Cooking minutes"),
            "servings" to Schema.integer("Number of servings"),
            "difficulty" to Schema.enumeration(listOf("Easy", "Medium", "Advanced")),
            "equipment" to Schema.array(Schema.string(), "Required equipment e.g. Hob, Oven, Air Fryer, Slow Cooker"),
            "dietaryTags" to Schema.array(Schema.string(), "Applicable dietary tags"),
            "allergens" to Schema.array(
                Schema.string(),
                "UK 14 allergen enum codes only: CELERY, GLUTEN, CRUSTACEANS, EGGS, FISH, LUPIN, MILK, MOLLUSCS, MUSTARD, NUTS, PEANUTS, SESAME, SOYA, SULPHITES"
            ),
            "caloriesPerServing" to Schema.integer("Estimated kcal per serving"),
            "proteinG" to Schema.double("Estimated protein grams per serving"),
            "carbsG" to Schema.double("Estimated carbs grams per serving"),
            "fatG" to Schema.double("Estimated fat grams per serving"),
            "satFatG" to Schema.double("Estimated saturated fat grams per serving"),
            "fibreG" to Schema.double("Estimated fibre grams per serving"),
            "sugarG" to Schema.double("Estimated sugar grams per serving"),
            "saltG" to Schema.double("Estimated salt grams per serving"),
            "estimatedCostPerServingGbp" to Schema.double("Estimated UK supermarket cost per serving in GBP"),
            "ingredients" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Ingredient name in UK English"),
                        "quantity" to Schema.double("Numeric quantity"),
                        "unit" to Schema.string("Unit: g, kg, ml, l, tsp, tbsp, each, slice"),
                        "department" to Schema.enumeration(
                            listOf("PRODUCE", "MEAT_FISH", "DAIRY_EGGS", "BAKERY", "FROZEN", "CUPBOARD", "HERBS_SPICES", "DRINKS")
                        )
                    )
                )
            ),
            "steps" to Schema.array(Schema.string(), "Clear numbered-ready instructions with exact quantities"),
            "substitutions" to Schema.string("Practical substitutions respecting allergies"),
            "storageGuidance" to Schema.string("UK food storage guidance"),
            "reheatingGuidance" to Schema.string("Safe reheating guidance"),
            "foodSafetyNote" to Schema.string("UK FSA-style food safety tip")
        )
    )

    private fun recipeConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recipeSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryRecipeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = recipeConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackRecipeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = recipeConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun generateStructuredRecipe(
        userPrompt: String,
        householdAllergens: Set<String>,
        customAllergens: Set<String>,
        dietaryTags: Set<String>,
        equipment: Set<String>,
        ownedIngredients: List<String>,
        servings: Int,
        image: Bitmap? = null
    ): Result<RecipeEntity> = try {
        val safetyClause = buildString {
            appendLine("You are a UK culinary recipe creator for Basket. Use British English and metric units (g, kg, ml, l, °C).")
            appendLine("STRICT MANDATORY ALLERGY SAFETY: NEVER include these allergens or ingredients containing them: ${householdAllergens.ifEmpty { setOf("None") }.joinToString(", ")}.")
            if (customAllergens.isNotEmpty()) {
                appendLine("Also strictly EXCLUDE custom allergens: ${customAllergens.joinToString(", ")}.")
            }
            if (dietaryTags.isNotEmpty()) appendLine("Dietary requirements: ${dietaryTags.joinToString(", ")}.")
            if (equipment.isNotEmpty()) appendLine("Available kitchen equipment: ${equipment.joinToString(", ")}.")
            if (ownedIngredients.isNotEmpty()) appendLine("Ingredients currently in the user's kitchen (prioritise where sensible): ${ownedIngredients.take(20).joinToString(", ")}.")
            appendLine("Target servings: $servings.")
            appendLine("User request: $userPrompt")
        }

        val input = content {
            if (image != null) image(image)
            text(safetyClause)
        }

        val rawJson = runWithFallback(primaryRecipeModel, fallbackRecipeModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(input).collect { chunk ->
                chunk.text?.let(buf::append)
            }
            buf.toString()
        }

        if (rawJson.isBlank()) {
            Result.failure(IllegalStateException("Gemini returned an empty recipe response."))
        } else {
            val json = JSONObject(rawJson)
            val title = json.getString("title").trim()
            val ingArray = json.getJSONArray("ingredients")
            val stepsArray = json.getJSONArray("steps")
            if (title.isBlank() || ingArray.length() == 0 || stepsArray.length() == 0) {
                return Result.failure(IllegalStateException("Generated recipe was incomplete. Please try again."))
            }

            val ingredientsPipe = (0 until ingArray.length()).joinToString(";;") { idx ->
                val o = ingArray.getJSONObject(idx)
                val name = o.optString("name").replace("|", " ").trim()
                val qty = o.optDouble("quantity", 1.0).coerceAtLeast(0.1)
                val unit = o.optString("unit", "each").trim()
                val dept = o.optString("department", "CUPBOARD").trim()
                "$name|$qty|$unit|$dept|0"
            }
            val stepsPipe = (0 until stepsArray.length()).joinToString(";;") { idx ->
                stepsArray.getString(idx).replace(";;", " ").trim()
            }
            val equipArr = json.optJSONArray("equipment")
            val equipCsv = if (equipArr != null) (0 until equipArr.length()).joinToString(", ") { equipArr.getString(it) } else "Hob"
            val dietArr = json.optJSONArray("dietaryTags")
            val dietCsv = if (dietArr != null) (0 until dietArr.length()).joinToString(", ") { dietArr.getString(it) } else ""
            val algArr = json.optJSONArray("allergens")
            val algCsv = if (algArr != null) (0 until algArr.length()).joinToString(", ") { algArr.getString(it).uppercase() } else ""
            val cuisine = json.optString("cuisine", "British")
            val imageKey = when {
                cuisine.contains("Indian", true) || cuisine.contains("Thai", true) -> "curry"
                cuisine.contains("Italian", true) -> "pasta"
                cuisine.contains("Japanese", true) || cuisine.contains("Chinese", true) || cuisine.contains("Korean", true) -> "ramen"
                title.contains("salmon", true) || title.contains("fish", true) -> "salmon"
                else -> "hero"
            }

            Result.success(
                RecipeEntity(
                    id = "ai_${UUID.randomUUID().toString().take(10)}",
                    title = title,
                    description = json.optString("description"),
                    cuisine = cuisine,
                    category = json.optString("category", "AI Created"),
                    mealSlot = json.optString("mealSlot", "DINNER"),
                    prepMinutes = json.optInt("prepMinutes", 10).coerceAtLeast(1),
                    cookMinutes = json.optInt("cookMinutes", 20).coerceAtLeast(0),
                    servings = json.optInt("servings", servings).coerceAtLeast(1),
                    difficulty = json.optString("difficulty", "Easy"),
                    equipmentCsv = equipCsv,
                    dietaryTagsCsv = dietCsv,
                    allergensCsv = algCsv,
                    caloriesPerServing = json.optInt("caloriesPerServing", 0),
                    proteinG = json.optDouble("proteinG", 0.0),
                    carbsG = json.optDouble("carbsG", 0.0),
                    fatG = json.optDouble("fatG", 0.0),
                    satFatG = json.optDouble("satFatG", 0.0),
                    fibreG = json.optDouble("fibreG", 0.0),
                    sugarG = json.optDouble("sugarG", 0.0),
                    saltG = json.optDouble("saltG", 0.0),
                    estimatedCostPerServingGbp = json.optDouble("estimatedCostPerServingGbp", 0.0),
                    ingredientsPipe = ingredientsPipe,
                    stepsPipe = stepsPipe,
                    substitutionsText = json.optString("substitutions"),
                    storageGuidance = json.optString("storageGuidance"),
                    reheatingGuidance = json.optString("reheatingGuidance"),
                    foodSafetyNote = json.optString("foodSafetyNote"),
                    imageKey = imageKey,
                    isAiGenerated = true
                )
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI recipe generation timed out", e)
        Result.failure(IllegalStateException("Recipe generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI recipe generation failed", e)
        Result.failure(e)
    }

    // ---- Structured Receipt Scanning (Vision) ----
    private val receiptSchema = Schema.obj(
        properties = mapOf(
            "supermarketName" to Schema.string("Detected UK supermarket name or Unknown"),
            "purchaseDateIso" to Schema.string("Purchase date YYYY-MM-DD if visible"),
            "totalAmountGbp" to Schema.double("Receipt grand total in GBP"),
            "discountAmountGbp" to Schema.double("Total discounts/loyalty savings in GBP"),
            "items" to Schema.array(
                Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string("Expanded readable product name"),
                        "quantity" to Schema.double("Numeric quantity or pack count"),
                        "unit" to Schema.string("g, ml, each, pack"),
                        "priceGbp" to Schema.double("Line price in GBP"),
                        "department" to Schema.enumeration(
                            listOf("PRODUCE", "MEAT_FISH", "DAIRY_EGGS", "BAKERY", "FROZEN", "CUPBOARD", "HERBS_SPICES", "DRINKS", "HOUSEHOLD")
                        ),
                        "confidenceNote" to Schema.string("Short note if text was abbreviated or unclear")
                    )
                )
            )
        )
    )

    private fun receiptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = receiptSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryReceiptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = receiptConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackReceiptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = receiptConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun scanReceipt(bitmap: Bitmap): Result<ParsedReceiptResult> = try {
        val prompt = content {
            image(bitmap)
            text(
                "Extract all grocery items, quantities, prices in GBP, discounts, supermarket name, and date from this UK supermarket receipt image. " +
                    "Do not invent items that are not visible. Mark abbreviated or uncertain lines in confidenceNote."
            )
        }
        val rawJson = runWithFallback(primaryReceiptModel, fallbackReceiptModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let(buf::append)
            }
            buf.toString()
        }
        if (rawJson.isBlank()) {
            Result.failure(IllegalStateException("Could not read receipt text. Try a clearer, brighter photo."))
        } else {
            val json = JSONObject(rawJson)
            val arr = json.optJSONArray("items")
            val items = if (arr != null) {
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    ParsedReceiptLine(
                        name = o.optString("name", "Unknown item"),
                        quantity = o.optDouble("quantity", 1.0).coerceAtLeast(0.1),
                        unit = o.optString("unit", "each"),
                        priceGbp = o.optDouble("priceGbp", 0.0).coerceAtLeast(0.0),
                        department = o.optString("department", "CUPBOARD"),
                        confidenceNote = o.optString("confidenceNote", "")
                    )
                }
            } else emptyList()

            Result.success(
                ParsedReceiptResult(
                    supermarketName = json.optString("supermarketName", "Unknown"),
                    purchaseDateIso = json.optString("purchaseDateIso", ""),
                    totalAmountGbp = json.optDouble("totalAmountGbp", items.sumOf { it.priceGbp }),
                    discountAmountGbp = json.optDouble("discountAmountGbp", 0.0),
                    items = items
                )
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Receipt scan timed out", e)
        Result.failure(IllegalStateException("Receipt scanning timed out. Please retry."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Receipt scan failed", e)
        Result.failure(e)
    }

    // ---- AI Chef Multi-turn Streaming ----
    private fun chefConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryChefModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = chefConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackChefModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = chefConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun streamChefReply(
        systemContext: String,
        history: List<Pair<String, String>>,
        userMessage: String,
        attachedImage: Bitmap? = null,
        onPartial: (String) -> Unit
    ): Result<String> = try {
        val chatHistory = mutableListOf<Content>()
        chatHistory.add(content("user") { text("System context for this session:\n$systemContext") })
        chatHistory.add(content("model") { text("Understood. I will assist as Basket's practical UK kitchen chef, strictly respecting all allergies, dietary requirements, equipment, and inventory.") })
        history.takeLast(12).forEach { (role, txt) ->
            chatHistory.add(content(role) { text(txt) })
        }

        val messageContent = content {
            if (attachedImage != null) image(attachedImage)
            text(userMessage)
        }

        val fullReply = runWithFallback(primaryChefModel, fallbackChefModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val buf = StringBuilder()
            chat.sendMessageStream(messageContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onPartial(buf.toString())
                }
            }
            buf.toString()
        }

        if (fullReply.isBlank()) {
            Result.failure(IllegalStateException("AI Chef returned an empty reply."))
        } else {
            Result.success(fullReply)
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI Chef timed out", e)
        Result.failure(IllegalStateException("AI Chef timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "AI Chef error", e)
        Result.failure(e)
    }

    suspend fun testConnection(): Result<String> = try {
        val reply = runWithFallback(primaryChefModel, fallbackChefModel) { model ->
            val r = model.generateContent("Reply with exactly: Basket AI connected.")
            r.text.orEmpty()
        }
        if (reply.isNotBlank()) Result.success("Connected via Firebase AI Logic ($PRIMARY_MODEL)")
        else Result.failure(IllegalStateException("Empty response from Gemini."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Connection test failed", e)
        Result.failure(e)
    }
}
