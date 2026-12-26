package com.personal.tracker.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tied to sleep, not to the clock, so it also works for people who sleep at odd hours. */
enum class Slot { WAKE, SLEEP }

enum class Area { FACE, HANDS }

enum class ProductKind { CLEANSER, TREATMENT, MOISTURISER, SUNSCREEN }

/** Only what the safety rules need to know about a product. */
enum class Active { NONE, RETINOID, EXFOLIATING_ACID, AZELAIC, VITAMIN_C, NIACINAMIDE, KOJIC }

enum class SkinStatus { DONE, PARTLY, SKIPPED }

/** Dates are yyyy-MM-dd. */
@Entity(tableName = "skin_product")
data class SkinProduct(
    @PrimaryKey val id: String,
    val name: String,
    val brand: String,
    val kind: ProductKind,
    val active: Active,
    val ingredients: String,
    val directions: String,
    val openedOn: String?,
    val expiresOn: String?,
    @Embedded val stamps: Stamps,
)

/**
 * A product in the routine. With [perWeek] it is used on that many days a week and never two in a row;
 * from [laterFrom] on, [laterPerWeek] applies instead. Steps sharing [rotate] take turns.
 */
@Entity(
    tableName = "skin_step",
    foreignKeys = [ForeignKey(entity = SkinProduct::class, parentColumns = ["id"], childColumns = ["productId"])],
    indices = [Index("productId")],
)
data class SkinStep(
    @PrimaryKey val id: String,
    val productId: String,
    val slot: Slot,
    val area: Area,
    val detail: String,
    val position: Int,
    val optional: Boolean,
    val perWeek: Int?,
    val laterPerWeek: Int?,
    val laterFrom: String?,
    val rotate: String?,
    @Embedded val stamps: Stamps,
)

/** One slot of one skincare day. [date] is the day the user woke, so Before sleep after midnight still belongs to it. */
@Entity(tableName = "skin_log", indices = [Index("date")])
data class SkinLog(
    @PrimaryKey val id: String,
    val date: String,
    val slot: Slot,
    val status: SkinStatus,
    val note: String,
    val loggedAt: Long,
    @Embedded val stamps: Stamps,
)

/** A product used in a log. The name is copied, so renaming a product does not rewrite the past. */
@Entity(
    tableName = "skin_use",
    foreignKeys = [
        ForeignKey(entity = SkinLog::class, parentColumns = ["id"], childColumns = ["logId"]),
        ForeignKey(entity = SkinProduct::class, parentColumns = ["id"], childColumns = ["productId"]),
    ],
    indices = [Index("logId"), Index("productId")],
)
data class SkinUse(@PrimaryKey val id: String, val logId: String, val productId: String, val name: String)

/** Each answer is 0 none, 1 mild, 2 strong. */
@Entity(tableName = "skin_check", indices = [Index("date")])
data class SkinCheck(
    @PrimaryKey val id: String,
    val date: String,
    val dryness: Int,
    val oiliness: Int,
    val irritation: Int,
    val breakouts: Int,
    val note: String,
    @Embedded val stamps: Stamps,
)

/** Kept apart from the routine on purpose: no rule or suggestion ever touches the hair treatment. */
@Entity(tableName = "hair_log", indices = [Index("date")])
data class HairLog(@PrimaryKey val id: String, val date: String, val loggedAt: Long, @Embedded val stamps: Stamps)
