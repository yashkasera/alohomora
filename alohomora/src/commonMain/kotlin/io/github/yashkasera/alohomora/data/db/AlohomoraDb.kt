package io.github.yashkasera.alohomora.data.db

import io.github.yashkasera.alohomora.data.datasource.local.DeepLinkDao
import io.github.yashkasera.alohomora.common.deeplink.DeepLinkVisit
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.TypeConverters
import io.github.yashkasera.alohomora.common.Error
import io.github.yashkasera.alohomora.common.Event
import io.github.yashkasera.alohomora.common.HeadersConverter
import io.github.yashkasera.alohomora.common.PropertiesConverter
import io.github.yashkasera.alohomora.common.Screen
import io.github.yashkasera.alohomora.common.Span
import io.github.yashkasera.alohomora.common.SpanEventsConverter
import io.github.yashkasera.alohomora.common.TrafficEntry
import io.github.yashkasera.alohomora.data.datasource.local.ErrorDao
import io.github.yashkasera.alohomora.data.datasource.local.EventDao
import io.github.yashkasera.alohomora.data.datasource.local.ScreenDao
import io.github.yashkasera.alohomora.data.datasource.local.SpanDao
import io.github.yashkasera.alohomora.data.datasource.local.TrafficDao

@Database(
    entities = [Event::class, TrafficEntry::class, Error::class, Screen::class, Span::class, DeepLinkVisit::class],
    // 9: added the DeepLinkVisit table for the deep link tester's history.
    // 8: Error gained `isFatal`, set only by the crash handler. Wipes captured data once.
    // 7: TrafficEntry and Event gained an index on `time`, which every list query orders by.
    //    Wipes captured data once, like every bump.
    // 6: TrafficEntry gained `requestBodyBase64`, the bytes of a binary request body. The
    //    destructive fallback wipes every captured traffic entry, event, error and span on upgrade.
    // 5: TrafficEntry gained `mockedBy` column for network mocking support.
    // 4: added the Span table for distributed trace capture.
    // 3: Error.id gained `autoGenerate`, which changes its column to AUTOINCREMENT.
    version = 9,
    exportSchema = false,
)
@ConstructedBy(AlohomoraDbConstructor::class)
@TypeConverters(PropertiesConverter::class, HeadersConverter::class, SpanEventsConverter::class)
internal abstract class AlohomoraDb : RoomDatabase() {
    abstract fun screenDao(): ScreenDao
    abstract fun errorDao(): ErrorDao
    abstract fun trafficDao(): TrafficDao
    abstract fun eventDao(): EventDao
    abstract fun spanDao(): SpanDao
    abstract fun deepLinkDao(): DeepLinkDao
}

@Suppress("KotlinNoActualForExpect")
internal expect object AlohomoraDbConstructor : RoomDatabaseConstructor<AlohomoraDb> {
    override fun initialize(): AlohomoraDb
}
