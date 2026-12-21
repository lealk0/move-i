package io.movei

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract as Documents
import android.provider.DocumentsContract.Document as Doc
import androidx.room.*
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import java.io.IOException

@Entity(tableName="roots")
data class Root(@PrimaryKey val uri:String, val name:String, val available:Boolean = false)

@Entity(tableName="videos",primaryKeys=["root","docId"])
data class LocalVideo(
    val root:String, val docId:String, val path:String, val bytes:Long, val modified:Long,
    val title:String, val year:Int?, val season:Int?, val episodes:String, val edition:String?,
    val present:Boolean=true
)

@Entity(tableName="metadata",primaryKeys=["root","docId"])
data class Metadata(val root:String,val docId:String,val sourcePath:String,val language:String,val manual:Boolean,val payload:String)

@Dao
abstract class LibraryDao {
    @Query("SELECT * FROM metadata WHERE root=:root AND docId=:id") abstract suspend fun item(root:String,id:String):Metadata?
    @Query("SELECT * FROM videos WHERE root=:root AND docId=:id") abstract suspend fun video(root:String,id:String):LocalVideo?
    @Query("SELECT * FROM metadata") abstract fun metadata():Flow<List<Metadata>>
    @Query("SELECT * FROM metadata") abstract suspend fun existing():List<Metadata>
    @Upsert abstract suspend fun put(item:Metadata)
    @Upsert abstract suspend fun putAll(items:List<Metadata>)
    @Query("DELETE FROM metadata WHERE root=:uri") abstract suspend fun clearMetadata(uri:String)
    @Query("DELETE FROM metadata WHERE root=:uri AND docId=:id") abstract suspend fun unlink(uri:String,id:String)
    @Query("SELECT * FROM roots ORDER BY name") abstract fun folders():Flow<List<Root>>
    @Query("SELECT * FROM roots") abstract suspend fun all():List<Root>
    @Query("SELECT * FROM videos ORDER BY title COLLATE NOCASE,season,path") abstract fun videos():Flow<List<LocalVideo>>
    @Query("SELECT * FROM videos WHERE root=:uri") abstract suspend fun prior(uri:String):List<LocalVideo>
    @Upsert abstract suspend fun save(root:Root)
    @Upsert abstract suspend fun saveVideos(rows:List<LocalVideo>)
    @Query("DELETE FROM videos WHERE root=:uri") abstract suspend fun clearIndex(uri:String)
    @Query("DELETE FROM roots WHERE uri=:uri") abstract suspend fun clearRoot(uri:String)
    @Transaction open suspend fun forget(uri:String) {
        clearMetadata(uri)
        clearIndex(uri)
        clearRoot(uri)
    }
    @Transaction open suspend fun finish(root:Root, changes:List<LocalVideo>) {
        saveVideos(changes)
        save(root.copy(available=true))
    }
}

@Database(entities=[Root::class, LocalVideo::class, Metadata::class],version=2,exportSchema=false)
abstract class IndexDb : RoomDatabase() {
    abstract fun library():LibraryDao
    companion object {
        @Volatile private var instance:IndexDb?=null
        fun open(context:Context) = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext,IndexDb::class.java,"move-i.db")
                .addMigrations(object:androidx.room.migration.Migration(1,2) {
                    override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS metadata (root TEXT NOT NULL, docId TEXT NOT NULL, sourcePath TEXT NOT NULL, language TEXT NOT NULL, manual INTEGER NOT NULL, payload TEXT NOT NULL, PRIMARY KEY(root,docId))")
                    }
                })
                .build().also { instance=it }
        }
    }
}

/** Each root is committed only after every directory has been read. Never writes to SAF. */
class Storage(context:Context) {
    private val resolver=context.contentResolver
    private val versions=context.getSharedPreferences("parser",Context.MODE_PRIVATE)
    val dao=IndexDb.open(context).library()
    private val fields=arrayOf(Doc.COLUMN_DOCUMENT_ID,Doc.COLUMN_DISPLAY_NAME,Doc.COLUMN_MIME_TYPE,
        Doc.COLUMN_SIZE,Doc.COLUMN_LAST_MODIFIED)
    private val extensions=setOf("mkv","mp4","m4v","webm","mov","avi","mpg","mpeg","ts","m2ts","flv","wmv","3gp","ogv","vob")
    private data class Dir(val id:String,val prefix:String)

    suspend fun scan(root:Root,progress:(Int)->Unit) {
        val tree=Uri.parse(root.uri)
        val rootId=Documents.getTreeDocumentId(tree)
        val rootName=resolver.query(Documents.buildDocumentUriUsingTree(tree,rootId),
            arrayOf(Doc.COLUMN_DISPLAY_NAME),null,null,null)?.use {
            if(it.moveToFirst()) it.getString(0) else null
        } ?: throw IOException("Root unavailable")
        val reindex=versions.getInt(root.uri,0)<5
        val previous=dao.prior(root.uri).associateBy { it.docId }.toMutableMap()
        val changes=mutableListOf<LocalVideo>()
        val visited=hashSetOf<String>()
        val queue=ArrayDeque<Dir>()
        queue.add(Dir(rootId,"$rootName/"))
        var found=0
        val job=currentCoroutineContext()
        while(queue.isNotEmpty()) {
            job.ensureActive()
            val dir=queue.removeFirst()
            if(!visited.add(dir.id)) continue
            val children=Documents.buildChildDocumentsUriUsingTree(tree,dir.id)
            val cursor=resolver.query(children,fields,null,null,null) ?: throw IOException("Directory unavailable")
            cursor.use {
                if(it.extras.getBoolean(Documents.EXTRA_LOADING,false)) throw IOException("Directory loading")
                while(it.moveToNext()) {
                    job.ensureActive()
                    val id=it.getString(0) ?: continue
                    val name=it.getString(1) ?: continue
                    val path=dir.prefix+name
                    if(it.getString(2)==Doc.MIME_TYPE_DIR) {
                        queue.add(Dir(id,"$path/"))
                        continue
                    }
                    if(name.substringAfterLast('.',"").lowercase() !in extensions) continue
                    val size=if(it.isNull(3)) -1L else it.getLong(3)
                    val modified=it.getLong(4)
                    val old=previous.remove(id)
                    found++
                    if(found%50==0) progress(found)
                    if(!reindex && old!=null && old.path==path && old.bytes==size && old.modified==modified && old.present) continue
                    val h=Identification.parse(path)
                    changes.add(LocalVideo(root.uri,id,path,size,modified,h.title,h.year,h.season,
                        h.episodes.joinToString(", "),h.edition))
                }
            }
        }
        changes.addAll(previous.values.filter { it.present }.map { it.copy(present=false) })
        job.ensureActive()
        dao.finish(root.copy(name=rootName),changes)
        versions.edit().putInt(root.uri,5).apply()
        progress(found)
    }
}
