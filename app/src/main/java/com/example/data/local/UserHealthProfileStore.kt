package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.HalalStatus
import com.example.data.model.HealthGrade
import com.example.data.model.ProductInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.healthProfileDataStore by preferencesDataStore(name = "shuddho_health_profile")

data class UserHealthProfile(
    val limitSugarDiabetes: Boolean = false,
    val limitSodiumHypertension: Boolean = false,
    val avoidDairyMilk: Boolean = false,
    val avoidPeanutsNuts: Boolean = false,
    val avoidGlutenWheat: Boolean = false,
    val strictHalalOnly: Boolean = true
)

data class PersonalHealthAlert(
    val titleBn: String,
    val titleEn: String,
    val isCritical: Boolean
)

class UserHealthProfileStore(private val context: Context) {

    private object Keys {
        val SUGAR = booleanPreferencesKey("limit_sugar_diabetes")
        val SODIUM = booleanPreferencesKey("limit_sodium_hypertension")
        val DAIRY = booleanPreferencesKey("avoid_dairy_milk")
        val NUTS = booleanPreferencesKey("avoid_peanuts_nuts")
        val GLUTEN = booleanPreferencesKey("avoid_gluten_wheat")
        val STRICT_HALAL = booleanPreferencesKey("strict_halal_only")
    }

    val profileFlow: Flow<UserHealthProfile> = context.healthProfileDataStore.data.map { prefs ->
        UserHealthProfile(
            limitSugarDiabetes = prefs[Keys.SUGAR] ?: false,
            limitSodiumHypertension = prefs[Keys.SODIUM] ?: false,
            avoidDairyMilk = prefs[Keys.DAIRY] ?: false,
            avoidPeanutsNuts = prefs[Keys.NUTS] ?: false,
            avoidGlutenWheat = prefs[Keys.GLUTEN] ?: false,
            strictHalalOnly = prefs[Keys.STRICT_HALAL] ?: true
        )
    }

    suspend fun updateProfile(profile: UserHealthProfile) {
        context.healthProfileDataStore.edit { prefs ->
            prefs[Keys.SUGAR] = profile.limitSugarDiabetes
            prefs[Keys.SODIUM] = profile.limitSodiumHypertension
            prefs[Keys.DAIRY] = profile.avoidDairyMilk
            prefs[Keys.NUTS] = profile.avoidPeanutsNuts
            prefs[Keys.GLUTEN] = profile.avoidGlutenWheat
            prefs[Keys.STRICT_HALAL] = profile.strictHalalOnly
        }
    }
}

object PersonalHealthAlertEvaluator {

    fun evaluate(product: ProductInfo, profile: UserHealthProfile): List<PersonalHealthAlert> {
        val alerts = mutableListOf<PersonalHealthAlert>()
        val lowerIng = product.ingredientsText.lowercase()
        val lowerAllergens = product.allergens.joinToString(" ").lowercase()
        val combined = "$lowerIng $lowerAllergens ${product.name.lowercase()}"

        if (profile.limitSugarDiabetes) {
            val sugar = product.sugarGrams
            if (sugar != null && sugar > 10.0) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "ডায়াবেটিস সতর্কতা: প্রতি ১০০ গ্রামে ${"%.1f".format(sugar)}g চিনি রয়েছে!",
                        titleEn = "Diabetes Alert: High sugar (${"%.1f".format(sugar)}g/100g) detected!",
                        isCritical = sugar > 20.0
                    )
                )
            } else if ("sugar" in lowerIng || "glucose" in lowerIng || "fructose" in lowerIng || "চিনি" in lowerIng) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "চিনি সতর্কতা: উপাদান তালিকায় চিনি বা সুইটেনার রয়েছে।",
                        titleEn = "Sugar Alert: Added sugars/syrups found in ingredients.",
                        isCritical = false
                    )
                )
            }
        }

        if (profile.limitSodiumHypertension) {
            val sodium = product.sodiumMg
            if (sodium != null && sodium > 400.0) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "উচ্চ রক্তচাপ সতর্কতা: প্রতি ১০০ গ্রামে ${sodium.toInt()}mg সোডিয়াম/লবণ রয়েছে!",
                        titleEn = "Blood Pressure Alert: High sodium (${sodium.toInt()}mg/100g) detected!",
                        isCritical = sodium > 700.0
                    )
                )
            }
        }

        if (profile.avoidDairyMilk) {
            if ("milk" in combined || "dairy" in combined || "lactose" in combined || "whey" in combined || "casein" in combined || "দুধ" in combined) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "দুধ / ডেইরি অ্যালার্জি সতর্কতা: পণ্যে দুগ্ধজাত উপাদান শনাক্ত হয়েছে!",
                        titleEn = "Dairy Allergy Alert: Milk/lactose ingredients detected!",
                        isCritical = true
                    )
                )
            }
        }

        if (profile.avoidPeanutsNuts) {
            if ("peanut" in combined || "nut" in combined || "almond" in combined || "hazelnut" in combined || "cashew" in combined || "বাদাম" in combined) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "বাদাম অ্যালার্জি সতর্কতা: পণ্যে বাদাম বা নাটস শনাক্ত হয়েছে!",
                        titleEn = "Nut Allergy Alert: Peanuts or tree nuts detected!",
                        isCritical = true
                    )
                )
            }
        }

        if (profile.avoidGlutenWheat) {
            if ("gluten" in combined || "wheat" in combined || "barley" in combined || "rye" in combined || "ময়দা" in combined || "গম" in combined) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "গ্লুটেন সতর্কতা: গম বা গ্লুটেনযুক্ত উপাদান রয়েছে!",
                        titleEn = "Gluten Alert: Wheat or gluten detected!",
                        isCritical = true
                    )
                )
            }
        }

        if (profile.strictHalalOnly) {
            if (product.halalStatus == HalalStatus.HARAM) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "হালাল প্রোফাইল সতর্কতা: এই পণ্যটি হারাম বা ব্যবহার অনুপযুক্ত হিসেবে চিহ্নিত!",
                        titleEn = "Strict Halal Alert: Product flagged as Haram / unsuitable!",
                        isCritical = true
                    )
                )
            } else if (product.halalStatus == HalalStatus.MASHBOOH) {
                alerts.add(
                    PersonalHealthAlert(
                        titleBn = "হালাল প্রোফাইল সতর্কতা: সন্দেহজনক উপাদান রয়েছে — প্যাকেট যাচাই করুন।",
                        titleEn = "Halal Alert: Doubtful (Mashbooh) additives detected.",
                        isCritical = false
                    )
                )
            }
        }

        if (product.healthGrade == HealthGrade.CRITICAL && alerts.none { it.isCritical }) {
            alerts.add(
                PersonalHealthAlert(
                    titleBn = "স্বাস্থ্য সতর্কতা: পণ্যের হেলথ গ্রেড CRITICAL (${product.healthScore}/100)।",
                    titleEn = "Health Alert: Product graded CRITICAL (${product.healthScore}/100).",
                    isCritical = true
                )
            )
        }

        return alerts
    }
}
