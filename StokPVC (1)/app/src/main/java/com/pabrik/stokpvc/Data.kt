package com.pabrik.stokpvc

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

val THICKNESSES = listOf(3, 5, 6, 8, 9, 10, 12, 15, 18)

object TxType {
    const val IN = "MASUK"
    const val INITIAL = "AWAL"
    const val SALE = "JUAL"
    const val REJECT = "REJECT"
}

/** Unik per ketebalan + warna + ukuran (memakai key yang sudah dinormalkan). */
@Entity(tableName = "stock", indices = [Index(value = ["thickness", "colorKey", "size"], unique = true)])
data class Stock(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val thickness: Int,
    val color: String,
    val colorKey: String,
    val size: String,
    val qty: Int
)

@Entity(tableName = "tx")
data class Tx(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val thickness: Int,
    val color: String,
    val size: String,
    val qty: Int,
    val time: Long,
    val shiftHead: String = "",
    val deliveryNo: String = "",
    val note: String = ""
)

private val spaces = Regex("\\s+")
private val sizeFormat = Regex("\\d+(\\.\\d+)?x\\d+(\\.\\d+)?")

fun cleanText(s: String) = s.trim().replace(spaces, " ")

fun colorKey(s: String): String {
    val key = cleanText(s).lowercase()
    return if (key == "abu-abu") "abu" else key
}

/** "122 X 244 cm" -> "122x244". Null jika format tidak dikenali. */
fun normalizeSize(s: String): String? {
    val v = s.lowercase().replace(spaces, "").removeSuffix("cm")
        .replace('×', 'x').replace('*', 'x').replace(',', '.')
    return v.takeIf { sizeFormat.matches(it) }
}

@Dao
interface StockDao {
    @Query("SELECT * FROM stock ORDER BY thickness, colorKey, size")
    fun stocks(): Flow<List<Stock>>

    @Query("SELECT * FROM tx ORDER BY time DESC, id DESC")
    fun history(): Flow<List<Tx>>

    @Query("SELECT * FROM stock WHERE thickness = :t AND colorKey = :c AND size = :s LIMIT 1")
    suspend fun find(t: Int, c: String, s: String): Stock?

    @Query("SELECT * FROM stock WHERE id = :id")
    suspend fun byId(id: Long): Stock?

    @Insert suspend fun insert(stock: Stock)
    @Insert suspend fun insert(tx: Tx)

    @Query("UPDATE stock SET qty = qty + :n WHERE id = :id")
    suspend fun add(id: Long, n: Int)

    // Hanya berkurang jika stok cukup, sehingga tidak bisa minus
    @Query("UPDATE stock SET qty = qty - :n WHERE id = :id AND qty >= :n")
    suspend fun reduce(id: Long, n: Int): Int
}

@Database(entities = [Stock::class, Tx::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): StockDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(context: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDb::class.java, "stok_pvc.db")
                .build().also { instance = it }
        }
    }
}

class Repository(private val db: AppDb) {
    private val dao = db.dao()
    val stocks = dao.stocks()
    val history = dao.history()

    suspend fun stockIn(thickness: Int, color: String, size: String, qty: Int, time: Long, head: String,
                        type: String = TxType.IN, note: String = "") =
        db.withTransaction {
            val key = colorKey(color)
            val name = when (key) {
                "putih" -> "Putih"
                "abu" -> "Abu"
                else -> cleanText(color)
            }
            val old = dao.find(thickness, key, size)
            if (old == null) dao.insert(Stock(thickness = thickness, color = name, colorKey = key, size = size, qty = qty))
            else dao.add(old.id, qty)
            dao.insert(Tx(type = type, thickness = thickness, color = old?.color ?: name,
                size = size, qty = qty, time = time, shiftHead = head, note = note))
        }

    /** false jika stok tidak cukup. */
    suspend fun stockOut(id: Long, qty: Int, type: String, time: Long, deliveryNo: String, note: String): Boolean =
        db.withTransaction {
            val s = dao.byId(id)
            if (s == null || qty <= 0 || dao.reduce(id, qty) == 0) false
            else {
                dao.insert(Tx(type = type, thickness = s.thickness, color = s.color, size = s.size,
                    qty = qty, time = time, deliveryNo = deliveryNo, note = note))
                true
            }
        }
}
