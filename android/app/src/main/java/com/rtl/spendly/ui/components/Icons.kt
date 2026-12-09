package com.rtl.spendly.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Work
import androidx.compose.ui.graphics.vector.ImageVector

/** Category icon keys are shared with the web app. */
val CATEGORY_ICONS: Map<String, ImageVector> = linkedMapOf(
    "shopping-basket" to Icons.Outlined.ShoppingBasket,
    "utensils" to Icons.Outlined.Restaurant,
    "car" to Icons.Outlined.DirectionsCar,
    "zap" to Icons.Outlined.Bolt,
    "home" to Icons.Outlined.Home,
    "shopping-bag" to Icons.Outlined.ShoppingBag,
    "heart-pulse" to Icons.Outlined.MonitorHeart,
    "graduation-cap" to Icons.Outlined.School,
    "clapperboard" to Icons.Outlined.Movie,
    "repeat" to Icons.Outlined.Repeat,
    "plane" to Icons.Outlined.Flight,
    "gift" to Icons.Outlined.CardGiftcard,
    "briefcase" to Icons.Outlined.Work,
    "coffee" to Icons.Outlined.LocalCafe,
    "dumbbell" to Icons.Outlined.FitnessCenter,
    "paw-print" to Icons.Outlined.Pets,
    "baby" to Icons.Outlined.ChildCare,
    "smartphone" to Icons.Outlined.Smartphone,
    "wifi" to Icons.Outlined.Wifi,
    "fuel" to Icons.Outlined.LocalGasStation,
    "shirt" to Icons.Outlined.Checkroom,
    "book" to Icons.Outlined.AutoStories,
    "wrench" to Icons.Outlined.Build,
    "landmark" to Icons.Outlined.AccountBalance,
    "circle" to Icons.Outlined.Circle,
    "circle-dashed" to Icons.Outlined.MoreHoriz,
    "circle-help" to Icons.Outlined.QuestionMark,
)

fun categoryIcon(key: String?): ImageVector = CATEGORY_ICONS[key] ?: Icons.Outlined.QuestionMark

val PICKABLE_ICONS = CATEGORY_ICONS.keys.filter { it != "circle-help" && it != "circle-dashed" }
val CATEGORY_COLORS = listOf("#16A34A", "#F97316", "#0EA5E9", "#EAB308", "#8B5CF6", "#EC4899", "#EF4444", "#6366F1", "#14B8A6", "#64748B")
