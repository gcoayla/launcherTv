package com.auratv.launcher.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.auratv.launcher.model.WatchNextFeed
import com.auratv.launcher.model.WatchNextItem
import com.auratv.launcher.model.WatchNextStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object WatchNextParser {
    fun computeProgressFraction(positionMs: Long, durationMs: Long): Float? {
        if (durationMs <= 0L || positionMs <= 0L) return null
        return (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0.02f, 1.0f)
    }

    fun formatSubtitle(episodeTitle: String?, description: String?, appLabel: String?): String {
        val ep = episodeTitle?.trim().orEmpty()
        val app = appLabel?.trim().orEmpty()
        return when {
            ep.isNotEmpty() && app.isNotEmpty() -> "$ep · $app"
            ep.isNotEmpty() -> ep
            app.isNotEmpty() -> app
            else -> description?.trim().orEmpty().take(48)
        }
    }
}

class WatchNextRepository(private val context: Context) {

    private val watchNextUri: Uri = Uri.parse("content://android.media.tv/watch_next_program")

    suspend fun loadWatchNext(appLabelsByPackage: Map<String, String>): WatchNextFeed = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return@withContext WatchNextFeed(WatchNextStatus.UNAVAILABLE, emptyList())
        }

        val projection = arrayOf(
            "_id",
            "package_name",
            "title",
            "episode_title",
            "short_description",
            "poster_art_uri",
            "thumbnail_uri",
            "intent_uri",
            "last_playback_position_millis",
            "duration_millis",
            "last_engagement_time_utc_millis",
            "browsable",
        )

        try {
            val items = mutableListOf<WatchNextItem>()
            context.contentResolver.query(
                watchNextUri,
                projection,
                null,
                null,
                "last_engagement_time_utc_millis DESC",
            )?.use { cursor ->
                val colId = cursor.getColumnIndex("_id")
                val colPkg = cursor.getColumnIndex("package_name")
                val colTitle = cursor.getColumnIndex("title")
                val colEp = cursor.getColumnIndex("episode_title")
                val colDesc = cursor.getColumnIndex("short_description")
                val colPoster = cursor.getColumnIndex("poster_art_uri")
                val colThumb = cursor.getColumnIndex("thumbnail_uri")
                val colIntent = cursor.getColumnIndex("intent_uri")
                val colPos = cursor.getColumnIndex("last_playback_position_millis")
                val colDur = cursor.getColumnIndex("duration_millis")
                val colEngaged = cursor.getColumnIndex("last_engagement_time_utc_millis")
                val colBrowsable = cursor.getColumnIndex("browsable")

                while (cursor.moveToNext() && items.size < 16) {
                    val browsable = if (colBrowsable >= 0 && !cursor.isNull(colBrowsable)) cursor.getInt(colBrowsable) else 1
                    if (browsable == 0) continue

                    val id = if (colId >= 0) cursor.getLong(colId) else continue
                    val pkg = if (colPkg >= 0) cursor.getString(colPkg).orEmpty() else ""
                    val title = if (colTitle >= 0) cursor.getString(colTitle).orEmpty().trim() else ""
                    if (title.isEmpty()) continue

                    val ep = if (colEp >= 0) cursor.getString(colEp) else null
                    val desc = if (colDesc >= 0) cursor.getString(colDesc) else null
                    val poster = (if (colPoster >= 0) cursor.getString(colPoster) else null)
                        ?.takeIf { it.isNotBlank() }
                        ?: (if (colThumb >= 0) cursor.getString(colThumb) else null)?.takeIf { it.isNotBlank() }
                    val intentUri = if (colIntent >= 0) cursor.getString(colIntent) else null
                    val posMs = if (colPos >= 0 && !cursor.isNull(colPos)) cursor.getLong(colPos) else 0L
                    val durMs = if (colDur >= 0 && !cursor.isNull(colDur)) cursor.getLong(colDur) else 0L
                    val engaged = if (colEngaged >= 0 && !cursor.isNull(colEngaged)) cursor.getLong(colEngaged) else 0L

                    items.add(
                        WatchNextItem(
                            id = id,
                            packageName = pkg,
                            title = title,
                            subtitle = WatchNextParser.formatSubtitle(ep, desc, appLabelsByPackage[pkg]),
                            posterUri = poster,
                            intentUri = intentUri,
                            progressFraction = WatchNextParser.computeProgressFraction(posMs, durMs),
                            lastEngagedMs = engaged,
                        )
                    )
                }
            }

            if (items.isNotEmpty()) {
                WatchNextFeed(WatchNextStatus.AVAILABLE, items)
            } else {
                WatchNextFeed(WatchNextStatus.EMPTY, emptyList())
            }
        } catch (_: SecurityException) {
            WatchNextFeed(WatchNextStatus.PERMISSION_REQUIRED, emptyList())
        } catch (_: Throwable) {
            WatchNextFeed(WatchNextStatus.UNAVAILABLE, emptyList())
        }
    }
}
