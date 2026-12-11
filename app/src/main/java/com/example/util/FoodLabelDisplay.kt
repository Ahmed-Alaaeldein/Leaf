package com.example.util

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.customfoods.domain.DEFAULT_CATEGORY_CUSTOM
import com.example.customfoods.domain.DEFAULT_CATEGORY_SUPPLEMENT
import com.example.customfoods.domain.PORTION_LABEL_ONE_SERVING
import com.example.recipes.domain.RECIPE_CATEGORY

/**
 * UI-layer display helper for persisted sentinel category and portion labels.
 * Storage, database rows, search/filtering, backups, and exports remain canonical English.
 */
object FoodLabelDisplay {

    @StringRes
    fun categoryStringResOrNull(raw: String): Int? = when (raw.trim()) {
        DEFAULT_CATEGORY_CUSTOM -> R.string.food_category_custom
        DEFAULT_CATEGORY_SUPPLEMENT -> R.string.food_category_supplement
        RECIPE_CATEGORY -> R.string.food_category_recipe
        else -> null
    }

    @StringRes
    fun portionStringResOrNull(raw: String): Int? = when {
        raw.trim().equals(PORTION_LABEL_ONE_SERVING, ignoreCase = true) ->
            R.string.food_portion_one_serving
        else -> null
    }

    fun category(lookup: (Int) -> String, raw: String): String {
        val resId = categoryStringResOrNull(raw) ?: return raw
        return lookup(resId)
    }

    fun category(resources: Resources, raw: String): String =
        category(resources::getString, raw)

    @Composable
    fun category(raw: String): String {
        val resources = LocalContext.current.resources
        return category(resources, raw)
    }

    fun portion(lookup: (Int) -> String, raw: String): String {
        val resId = portionStringResOrNull(raw) ?: return raw
        return lookup(resId)
    }

    fun portion(resources: Resources, raw: String): String =
        portion(resources::getString, raw)

    @Composable
    fun portion(raw: String): String {
        val resources = LocalContext.current.resources
        return portion(resources, raw)
    }
}
