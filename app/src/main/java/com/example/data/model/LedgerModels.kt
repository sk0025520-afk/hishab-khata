package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TransactionType(val labelBn: String) {
    EXPENSE("খরচ"),
    INCOME("আয়");

    companion object {
        fun fromRaw(raw: String): TransactionType =
            entries.firstOrNull { it.name == raw } ?: EXPENSE
    }
}

enum class LedgerCategory(
    val labelBn: String,
    val type: TransactionType,
    val icon: ImageVector,
    val accentColor: Color
) {
    // Expense categories
    FOOD("বাজার ও খাবার", TransactionType.EXPENSE, Icons.Rounded.Restaurant, Color(0xFFC84B31)),
    TRANSPORT("যাতায়াত", TransactionType.EXPENSE, Icons.Rounded.DirectionsBus, Color(0xFF2E6FA8)),
    BILLS("ভাড়া ও বিল", TransactionType.EXPENSE, Icons.Rounded.ReceiptLong, Color(0xFFC98A1C)),
    HEALTH("চিকিৎসা", TransactionType.EXPENSE, Icons.Rounded.MedicalServices, Color(0xFF19858A)),
    EDUCATION("শিক্ষা", TransactionType.EXPENSE, Icons.Rounded.School, Color(0xFF7B5EA7)),
    SHOPPING("কেনাকাটা", TransactionType.EXPENSE, Icons.Rounded.ShoppingBag, Color(0xFFD67242)),
    ENTERTAINMENT("বিনোদন", TransactionType.EXPENSE, Icons.Rounded.Movie, Color(0xFFAE4C78)),
    OTHER_EXPENSE("অন্যান্য খরচ", TransactionType.EXPENSE, Icons.Rounded.MoreHoriz, Color(0xFF6B7C6E)),

    // Income categories
    SALARY("বেতন", TransactionType.INCOME, Icons.Rounded.Payments, Color(0xFF0F6B51)),
    BUSINESS("ব্যবসা", TransactionType.INCOME, Icons.Rounded.Storefront, Color(0xFF13865F)),
    FREELANCE("ফ্রিল্যান্স", TransactionType.INCOME, Icons.Rounded.LaptopMac, Color(0xFF2E6FA8)),
    GIFT("উপহার/বোনাস", TransactionType.INCOME, Icons.Rounded.CardGiftcard, Color(0xFFC98A1C)),
    OTHER_INCOME("অন্যান্য আয়", TransactionType.INCOME, Icons.Rounded.BusinessCenter, Color(0xFF5D7B6F));

    companion object {
        fun forType(type: TransactionType): List<LedgerCategory> =
            entries.filter { it.type == type }

        fun fromRaw(raw: String, fallbackType: TransactionType = TransactionType.EXPENSE): LedgerCategory =
            entries.firstOrNull { it.name == raw }
                ?: if (fallbackType == TransactionType.INCOME) OTHER_INCOME else OTHER_EXPENSE
    }
}

enum class PaymentMethod(
    val labelBn: String,
    val icon: ImageVector
) {
    CASH("নগদ", Icons.Rounded.Wallet),
    BKASH("বিকাশ", Icons.Rounded.PhoneAndroid),
    NAGAD("নগদ অ্যাপ", Icons.Rounded.PhoneAndroid),
    BANK("ব্যাংক", Icons.Rounded.AccountBalance),
    CARD("কার্ড", Icons.Rounded.CreditCard);

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class DateRangeFilter(val labelBn: String) {
    TODAY("আজ"),
    WEEK("৭ দিন"),
    MONTH("এই মাস"),
    ALL("সব")
}

@Keep
@IgnoreExtraProperties
data class LedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    val type: String = TransactionType.EXPENSE.name,
    val category: String = LedgerCategory.FOOD.name,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val note: String? = null,
    val dateEpochMillis: Long = 0L,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: TransactionType get() = TransactionType.fromRaw(type)
    val parsedCategory: LedgerCategory get() = LedgerCategory.fromRaw(category, parsedType)
    val parsedPayment: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class UserPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthlyBudget: Double = 25000.0,
    val useBengaliDigits: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CategoryBreakdown(
    val category: LedgerCategory,
    val totalAmount: Double,
    val percentage: Float,
    val count: Int
)

data class DailyFlowPoint(
    val dateKey: String,
    val label: String,
    val income: Double,
    val expense: Double
)
