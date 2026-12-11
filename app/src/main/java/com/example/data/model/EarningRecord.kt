package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GojekContainer
import com.example.ui.theme.GojekGreen
import com.example.ui.theme.GojekOnContainer
import com.example.ui.theme.GrabContainer
import com.example.ui.theme.GrabGreen
import com.example.ui.theme.GrabOnContainer
import com.example.ui.theme.InDriveContainer
import com.example.ui.theme.InDriveLime
import com.example.ui.theme.InDriveOnContainer
import com.example.ui.theme.ShopeeContainer
import com.example.ui.theme.ShopeeOnContainer
import com.example.ui.theme.ShopeeOrange
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class OjolPlatform(
    val displayName: String,
    val shortBadge: String,
    val brandColor: Color,
    val containerColor: Color,
    val contentColor: Color
) {
    GOJEK(
        displayName = "Gojek",
        shortBadge = "GJK",
        brandColor = GojekGreen,
        containerColor = GojekContainer,
        contentColor = GojekOnContainer
    ),
    GRAB(
        displayName = "Grab",
        shortBadge = "GRB",
        brandColor = GrabGreen,
        containerColor = GrabContainer,
        contentColor = GrabOnContainer
    ),
    INDRIVE(
        displayName = "inDrive",
        shortBadge = "IND",
        brandColor = InDriveLime,
        containerColor = InDriveContainer,
        contentColor = InDriveOnContainer
    ),
    SHOPEE_FOOD(
        displayName = "ShopeeFood",
        shortBadge = "SPF",
        brandColor = ShopeeOrange,
        containerColor = ShopeeContainer,
        contentColor = ShopeeOnContainer
    );

    companion object {
        fun fromRaw(raw: String): OjolPlatform =
            entries.firstOrNull { it.name == raw } ?: GOJEK
    }
}

@Keep
@IgnoreExtraProperties
data class EarningRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val platform: String = OjolPlatform.GOJEK.name,
    val amount: Long = 0L,
    val bonusAmount: Long = 0L,
    val expenseAmount: Long = 0L,
    val orderCount: Long = 1L,
    val dateMillis: Long = 0L,
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val platformEnum: OjolPlatform
        get() = OjolPlatform.fromRaw(platform)

    val grossTotal: Long
        get() = amount + bonusAmount

    val netAmount: Long
        get() = (amount + bonusAmount) - expenseAmount
}
